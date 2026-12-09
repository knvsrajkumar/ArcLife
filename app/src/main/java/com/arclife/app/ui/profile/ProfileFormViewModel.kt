package com.arclife.app.ui.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.repo.CycleRepository
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.domain.BodyRules
import com.arclife.app.domain.OnboardingRules
import com.arclife.app.domain.WomensHealthRules
import com.arclife.app.domain.ActivityLevel
import com.arclife.app.domain.DietPreference
import com.arclife.app.domain.FitnessExperience
import com.arclife.app.domain.Gender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ProfileForm(
    val name: String = "",
    val dobEpochDay: Long? = null,
    val gender: Gender? = null,
    val height: String = "",
    val weight: String = "",
    val target: String = "",
    val activity: ActivityLevel = ActivityLevel.LIGHT,
    val experience: FitnessExperience = FitnessExperience.BEGINNER,
    val diet: DietPreference = DietPreference.NO_PREFERENCE,
    val restrictions: String = "",
    val limitations: String = "",
    val goals: String = "",
    val notes: String = "",
    val bedtimeMinutes: Int? = null,
    val wakeMinutes: Int? = null,
    val water: String = "",
    val pregnantOrBreastfeeding: Boolean = false,
    val hasHealthCondition: Boolean = false
)

data class FormErrors(
    val name: String? = null,
    val dob: String? = null,
    val height: String? = null,
    val weight: String? = null,
    val target: String? = null,
    val water: String? = null
) {
    val any: Boolean get() = listOf(name, dob, height, weight, target, water).any { it != null }
}

class ProfileFormViewModel(
    private val repo: ProfileRepository,
    private val cycle: CycleRepository
) : ViewModel() {
    var form by mutableStateOf(ProfileForm())
        private set
    var errors by mutableStateOf(FormErrors())
        private set
    var saving by mutableStateOf(false)
        private set

    /**
     * Set when a gender change would hide existing cycle data; the screen then asks the
     * user to keep it (hidden) or delete it. Cycle data is never deleted without asking.
     */
    var pendingCycleQuestion by mutableStateOf<ProfileEntity?>(null)
        private set

    private var savedGender: Gender? = null

    init {
        // Pre-fill from the saved profile, but only if the user hasn't started typing yet.
        viewModelScope.launch {
            repo.getProfile()?.let {
                savedGender = Gender.from(it.gender)
                if (form == ProfileForm()) form = it.toForm()
            }
        }
    }

    fun update(transform: (ProfileForm) -> ProfileForm) {
        form = transform(form)
    }

    fun save(onDone: () -> Unit) {
        val result = validate(form)
        errors = result.first
        val entity = result.second
        if (errors.any || entity == null || saving) return
        saving = true
        viewModelScope.launch {
            val newGender = Gender.from(entity.gender)
            if (WomensHealthRules.mustAskAboutCycleData(savedGender, newGender, cycle.hasData())) {
                saving = false
                pendingCycleQuestion = entity
                return@launch
            }
            persist(entity, deleteCycleData = false, onDone = onDone)
        }
    }

    /** Answer to the cycle-data question: keep it hidden (true) or delete it (false). */
    fun answerCycleQuestion(keepData: Boolean, onDone: () -> Unit) {
        val entity = pendingCycleQuestion ?: return
        pendingCycleQuestion = null
        saving = true
        viewModelScope.launch { persist(entity, deleteCycleData = !keepData, onDone = onDone) }
    }

    fun cancelCycleQuestion() {
        pendingCycleQuestion = null
    }

    private suspend fun persist(entity: ProfileEntity, deleteCycleData: Boolean, onDone: () -> Unit) {
        val ok = try {
            if (deleteCycleData) cycle.deleteAll()
            repo.saveProfile(entity)
            savedGender = Gender.from(entity.gender)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errors = errors.copy(name = "Could not save (${e.javaClass.simpleName}). Please try again.")
            false
        } finally {
            saving = false
        }
        if (ok) onDone()
    }

    private fun validate(f: ProfileForm): Pair<FormErrors, ProfileEntity?> {
        fun num(s: String) = s.trim().replace(',', '.').toFloatOrNull()

        val name = f.name.trim()
        val height = if (f.height.isBlank()) null else num(f.height)
        val weight = if (f.weight.isBlank()) null else num(f.weight)
        val target = if (f.target.isBlank()) null else num(f.target)
        val water = if (f.water.isBlank()) null else f.water.trim().toIntOrNull()
        val today = LocalDate.now().toEpochDay()

        val errs = FormErrors(
            name = OnboardingRules.validateName(name),
            dob = f.dobEpochDay?.let {
                if (it > today) "Date of birth can't be in the future"
                else if ((today - it) / 365.25 > 120) "Please check the date of birth"
                else null
            },
            // Height and weight are optional: blank is fine, but typed values must be plausible.
            height = if (f.height.isNotBlank() && height == null) "Enter height in cm (50–260) or leave blank"
            else BodyRules.heightError(height),
            weight = if (f.weight.isNotBlank() && weight == null) "Enter weight in kg (20–400) or leave blank"
            else BodyRules.weightError(weight),
            target = if (f.target.isNotBlank() && (target == null || target !in 20f..400f))
                "Enter a target in kg (20–400) or leave blank" else null,
            water = if (f.water.isNotBlank() && (water == null || water !in 500..8000))
                "Enter ml between 500 and 8000, or leave blank for automatic" else null
        )
        if (errs.any) return errs to null

        val entity = ProfileEntity(
            name = name,
            dobEpochDay = f.dobEpochDay,
            gender = f.gender?.name,
            heightCm = height,
            currentWeightKg = weight,
            targetWeightKg = target,
            activityLevel = f.activity.name,
            fitnessExperience = f.experience.name,
            dietPreference = f.diet.name,
            restrictions = f.restrictions.trim(),
            workoutLimitations = f.limitations.trim(),
            lifestyleGoals = f.goals.trim(),
            notes = f.notes.trim(),
            bedtimeMinutes = f.bedtimeMinutes,
            wakeMinutes = f.wakeMinutes,
            waterTargetMl = water,
            pregnantOrBreastfeeding = f.pregnantOrBreastfeeding,
            hasHealthCondition = f.hasHealthCondition,
            createdAt = 0L, // set by the repository
            updatedAt = 0L
        )
        return errs to entity
    }
}

private fun trimNumber(v: Float): String =
    if (v % 1f == 0f) v.toInt().toString() else v.toString()

private fun ProfileEntity.toForm() = ProfileForm(
    name = name,
    dobEpochDay = dobEpochDay,
    gender = Gender.from(gender),
    height = heightCm?.let { trimNumber(it) } ?: "",
    weight = currentWeightKg?.let { trimNumber(it) } ?: "",
    target = targetWeightKg?.let { trimNumber(it) } ?: "",
    activity = ActivityLevel.from(activityLevel),
    experience = FitnessExperience.from(fitnessExperience),
    diet = DietPreference.from(dietPreference),
    restrictions = restrictions,
    limitations = workoutLimitations,
    goals = lifestyleGoals,
    notes = notes,
    bedtimeMinutes = bedtimeMinutes,
    wakeMinutes = wakeMinutes,
    water = waterTargetMl?.toString() ?: "",
    pregnantOrBreastfeeding = pregnantOrBreastfeeding,
    hasHealthCondition = hasHealthCondition
)
