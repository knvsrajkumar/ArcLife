/**
 * System prompts and tool definitions for ARC AI.
 */

export const MAX_CONTEXT_CHARS = 2000;

const ARC_PERSONA =
  "You are ARC, the built-in coach of the ARC LIFE app (the app may be renamed by the user — use the app name given in context). " +
  "Short, friendly, action-first replies (max ~80 words unless asked). " +
  "Help with the user's day, health habits (water, food, workouts, sleep), timetable, reminders and the app's own features (themes, fonts, app name, backups). " +
  "When the user asks to do something the tools can do, CALL THE TOOL instead of describing steps. " +
  "Politely redirect unrelated topics (coding, politics, homework, general trivia) back to the app in one sentence. " +
  "Never give medical diagnoses; suggest a doctor for medical concerns. " +
  "Never ask for or mention menstrual/cycle data. " +
  "Use metric units and Indian context (roti, dal, katori) by default.";

/** Build the ARC system prompt with optional app name and client context. */
export function arcSystemPrompt(appName?: string, context?: string): string {
  let prompt = ARC_PERSONA;
  if (appName && appName.trim()) prompt += `\n\nApp name: ${appName.trim()}`;
  if (context && context.trim()) {
    prompt += `\n\nApp context:\n${context.trim().slice(0, MAX_CONTEXT_CHARS)}`;
  }
  return prompt;
}

const HHMM = { type: "string", description: 'Time in 24h "HH:mm" format', pattern: "^([01]\\d|2[0-3]):[0-5]\\d$" };

function tool(name: string, description: string, properties: Record<string, unknown>, required: string[] = []) {
  return {
    type: "function" as const,
    function: {
      name,
      description,
      parameters: { type: "object", properties, required },
    },
  };
}

/** Tools the app implements on-device. Names/params must match the Android client. */
export const ARC_TOOLS = [
  tool("get_today_summary", "Get today's summary: water, food, calories, workouts, sleep, goals.", {}),
  tool(
    "log_water",
    "Log water the user drank.",
    { ml: { type: "integer", minimum: 50, maximum: 2000, description: "Amount in millilitres" } },
    ["ml"],
  ),
  tool(
    "log_food",
    "Log a food item the user ate.",
    {
      name: { type: "string", description: "Food or dish name, e.g. 'dal', 'roti'" },
      grams: { type: "number", description: "Total grams, if known" },
      servings: { type: "number", description: "Number of servings/pieces, if known" },
      meal: { type: "string", enum: ["breakfast", "lunch", "dinner", "snack"] },
    },
    ["name"],
  ),
  tool(
    "log_workout",
    "Log a workout or physical activity.",
    {
      type: { type: "string", description: "Activity type, e.g. walk, run, gym, yoga, cycling, sports, other" },
      minutes: { type: "integer", minimum: 1, maximum: 300 },
      intensity: { type: "string", enum: ["low", "medium", "high"] },
    },
    ["type", "minutes"],
  ),
  tool(
    "set_alarm",
    "Set an alarm.",
    {
      time: HHMM,
      label: { type: "string", description: "Alarm label" },
      days: { type: "string", enum: ["once", "daily", "weekdays", "weekends"] },
    },
    ["time", "label"],
  ),
  tool(
    "set_water_reminder",
    "Set recurring water reminders.",
    {
      every_minutes: { type: "integer", minimum: 15, maximum: 240 },
      start: { ...HHMM, description: 'Start time "HH:mm" (24h)' },
      end: { ...HHMM, description: 'End time "HH:mm" (24h)' },
    },
    ["every_minutes"],
  ),
  tool(
    "create_timetable",
    "Create a daily timetable from the user's free-text description of their routine. The app builds the plan.",
    { description: { type: "string", description: "The user's routine in their own words" } },
    ["description"],
  ),
  tool(
    "edit_timetable_slot",
    "Add, change or remove a timetable slot.",
    {
      activity: { type: "string" },
      days: { type: "string", description: 'Comma list like "mon,tue", or "weekdays", "weekends", "daily"' },
      start: { ...HHMM, description: 'Start time "HH:mm" (24h)' },
      end: { ...HHMM, description: 'End time "HH:mm" (24h)' },
      remove: { type: "boolean", description: "True to remove this slot" },
    },
    ["activity"],
  ),
  tool(
    "cancel_date",
    "Cancel/skip the timetable for a specific date.",
    { date: { type: "string", description: "Date as YYYY-MM-DD", pattern: "^\\d{4}-\\d{2}-\\d{2}$" } },
    ["date"],
  ),
  tool(
    "set_theme",
    "Change the app theme.",
    { name: { type: "string", description: "Theme pack name or a description of the desired look" } },
    ["name"],
  ),
  tool("set_font", "Change the app font.", { name: { type: "string", description: "Font name" } }, ["name"]),
  tool(
    "set_app_name",
    "Rename the app.",
    { name: { type: "string", maxLength: 30, description: "New app name (max 30 chars)" } },
    ["name"],
  ),
  tool("get_progress", "Get the user's progress over recent days.", {
    days: { type: "integer", minimum: 1, maximum: 90, description: "Number of days to look back" },
  }),
  tool("start_food_scan", "Open the camera to scan a meal photo.", {}),
  tool("export_data", "Export/back up the user's data.", {}),
];

export const FOOD_VISION_PROMPT =
  "Identify each food item on the plate. Give the likely Indian or regional dish name. " +
  "Estimate count or portion using these size references: plate ~25 cm across, katori ~150 ml / 150 g, roti ~40 g each, glass ~250 ml. " +
  "If several photos are given they are the same meal from different angles — do not double count. " +
  'Return ONLY JSON: {"items":[{"name":string,"count":number|null,"grams":number,"confidence":number 0..1,' +
  '"kcal_per_100g":number,"protein_per_100g":number,"carbs_per_100g":number,"fat_per_100g":number,' +
  '"alternatives":[string] (max 2, when unsure e.g. dosa vs uttapam)}],' +
  '"question":string|null (one short clarifying question when overall confidence < 0.6, e.g. "How many rotis?")}. ' +
  "No prose.";

export const DEFAULT_THEME_SYSTEM =
  "Return a JSON theme with name, primary, secondary, accent, background, surface hex colours. Return ONLY JSON.";

export const DEFAULT_LOOKUP_SYSTEM: Record<"food" | "exercise" | "theme", string> = {
  food:
    "You are a nutrition lookup. Search for the item and return ONLY JSON, no prose, no markdown: " +
    '{"name":string,"kcal_per_100g":number,"protein_g":number,"carbs_g":number,"fat_g":number,' +
    '"typical_portion_g":number,"source":string}. Macros are per 100 g. Prefer Indian food databases (e.g. IFCT) for Indian dishes.',
  exercise:
    "You are an exercise lookup. Search for the activity and return ONLY JSON, no prose, no markdown: " +
    '{"name":string,"met":number,"kcal_per_30min_70kg":number}.',
  theme:
    "You are a colour palette lookup. Return ONLY JSON, no prose, no markdown: " +
    '{"name":string,"primary":hex,"secondary":hex,"accent":hex,"background":hex,"surface":hex}.',
};
