package com.arclife.app.ui.common

import com.arclife.app.data.db.ProfileEntity
import com.arclife.app.data.prefs.AppSettings
import com.arclife.app.domain.ActivityLevel
import com.arclife.app.domain.Gender
import com.arclife.app.domain.HealthCalculator
import com.arclife.app.domain.WomensHealthRules
import java.time.LocalDate

fun ProfileEntity.ageYears(today: Long = LocalDate.now().toEpochDay()): Int? =
    dobEpochDay?.let { HealthCalculator.ageYears(it, today) }

/** Shared guidance so every screen applies the same safety rules. */
fun ProfileEntity.guidance(today: Long = LocalDate.now().toEpochDay()): HealthCalculator.Guidance =
    HealthCalculator.guidance(
        HealthCalculator.Inputs(
            weightKg = currentWeightKg?.toDouble(),
            heightCm = heightCm?.toDouble(),
            targetWeightKg = targetWeightKg?.toDouble(),
            ageYears = ageYears(today),
            gender = Gender.from(gender),
            activity = ActivityLevel.from(activityLevel),
            pregnantOrBreastfeeding = pregnantOrBreastfeeding,
            hasHealthCondition = hasHealthCondition
        )
    )

/** Water target the user set, or the automatic one. */
fun ProfileEntity.waterTarget(): Int = waterTargetMl ?: HealthCalculator.waterTargetOrDefault(currentWeightKg?.toDouble())

/** true once both height and weight are in the profile. */
fun ProfileEntity.hasBodyData(): Boolean = heightCm != null && currentWeightKg != null

/** Women's Health appears only when gender is Female AND its own switch is on. */
fun womensHealthVisible(profile: ProfileEntity?, settings: AppSettings?): Boolean =
    WomensHealthRules.isVisible(Gender.from(profile?.gender), settings?.womensHealthEnabled == true)

/** Whether the Women's Health option exists at all for this profile (Female only). */
fun womensHealthAvailable(profile: ProfileEntity?): Boolean =
    WomensHealthRules.isAvailable(Gender.from(profile?.gender))
