import { z } from "zod";

/** Mirrors /contract/README.md. The Kotlin app validates the same fixtures. */

export const MAX_QUESTION_LENGTH = 500;
export const MAX_PANELS = 12;
/** Top-level (depth 0) Panels in a Briefing, each in its own Slot. */
export const MIN_TOP_LEVEL_PANELS = 2;
export const MAX_TOP_LEVEL_PANELS = 6;
export const MAX_SOURCES = 12;
export const MIN_CHART_POINTS = 2;
export const MAX_CHART_POINTS = 12;
export const MAX_AXIS_LABEL = 40;
export const MAX_POINT_LABEL = 24;
export const MIN_TIMELINE_ENTRIES = 2;
export const MAX_TIMELINE_ENTRIES = 12;
export const MAX_TIMELINE_LABEL = 140;

export const SlotSchema = z.enum(["center", "left", "right", "farLeft", "farRight", "below"]);

const nonBlank = (max: number) =>
  z
    .string()
    .max(max)
    .refine((s) => s.trim().length > 0, "must not be blank");

export const SummaryContentSchema = z.object({ text: nonBlank(4000) }).strict();

export const SourceItemSchema = z
  .object({
    title: nonBlank(200),
    url: z.url({ protocol: /^https?$/ }).max(2000),
    publisher: z.string().max(80).nullable(),
  })
  .strict();

export const ChartKindSchema = z.enum(["bar", "line"]);

export const ChartPointSchema = z.object({ label: nonBlank(MAX_POINT_LABEL), value: z.number().finite() }).strict();

export const ChartContentSchema = z
  .object({
    kind: ChartKindSchema,
    xLabel: nonBlank(MAX_AXIS_LABEL),
    yLabel: nonBlank(MAX_AXIS_LABEL),
    points: z.array(ChartPointSchema).min(MIN_CHART_POINTS).max(MAX_CHART_POINTS),
  })
  .strict();

/** [year, month, day]; month/day are 0 when the date is only a year or a month. Negative years are BCE. */
export type TimelineDate = [number, number, number];

const TIMELINE_DATE = /^(-?\d{1,6})(?:-(\d{2})(?:-(\d{2}))?)?$/;

const daysIn = (year: number, month: number): number =>
  month === 2 ? (year % 4 === 0 && (year % 100 !== 0 || year % 400 === 0) ? 29 : 28) : [4, 6, 9, 11].includes(month) ? 30 : 31;

/** Parses `YYYY`, `YYYY-MM` or `YYYY-MM-DD` (leading `-` for BCE); null if it isn't a real date in that form. */
export function parseTimelineDate(text: string): TimelineDate | null {
  const match = TIMELINE_DATE.exec(text);
  if (!match) return null;
  const year = Number(match[1]);
  const month = match[2] ? Number(match[2]) : 0;
  const day = match[3] ? Number(match[3]) : 0;
  if (match[2] && (month < 1 || month > 12)) return null;
  if (match[3] && (day < 1 || day > daysIn(year, month))) return null;
  return [year, month, day];
}

/** Chronological order; a year alone sorts before the months of that year. Unparseable dates sort last. */
export function compareTimelineDates(a: string, b: string): number {
  const x = parseTimelineDate(a);
  const y = parseTimelineDate(b);
  if (!x || !y) return x ? -1 : y ? 1 : 0;
  return x[0] - y[0] || x[1] - y[1] || x[2] - y[2];
}

export const TimelineEntrySchema = z
  .object({
    date: z.string().refine((d) => parseTimelineDate(d) !== null, "date must be YYYY, YYYY-MM or YYYY-MM-DD"),
    label: nonBlank(MAX_TIMELINE_LABEL),
  })
  .strict();

export const TimelineContentSchema = z
  .object({ entries: z.array(TimelineEntrySchema).min(MIN_TIMELINE_ENTRIES).max(MAX_TIMELINE_ENTRIES) })
  .strict()
  .refine(
    ({ entries }) => entries.every((e, i) => i === 0 || compareTimelineDates(entries[i - 1]!.date, e.date) <= 0),
    "timeline entries must be in chronological order",
  );

export const SourcesContentSchema = z.object({ items: z.array(SourceItemSchema).min(1).max(MAX_SOURCES) }).strict();

const PanelBase = {
  id: nonBlank(64),
  title: nonBlank(120),
  slot: SlotSchema,
  parentId: z.string().min(1).nullable(),
  depth: z.number().int().min(0).max(2),
  closed: z.boolean(),
};

export const PanelSchema = z.discriminatedUnion("type", [
  z.object({ ...PanelBase, type: z.literal("summary"), content: SummaryContentSchema }).strict(),
  z.object({ ...PanelBase, type: z.literal("sources"), content: SourcesContentSchema }).strict(),
  z.object({ ...PanelBase, type: z.literal("chart"), content: ChartContentSchema }).strict(),
  z.object({ ...PanelBase, type: z.literal("timeline"), content: TimelineContentSchema }).strict(),
]);

export const BriefingSchema = z
  .object({
    id: nonBlank(64),
    question: nonBlank(MAX_QUESTION_LENGTH),
    createdAt: z.iso.datetime(),
    isSample: z.boolean(),
    panels: z.array(PanelSchema).min(1).max(MAX_PANELS),
  })
  .strict()
  .superRefine((briefing, ctx) => {
    const topLevel = briefing.panels.filter((p) => p.depth === 0);
    if (topLevel.length < MIN_TOP_LEVEL_PANELS || topLevel.length > MAX_TOP_LEVEL_PANELS) {
      ctx.addIssue({
        code: "custom",
        path: ["panels"],
        message: `needs ${MIN_TOP_LEVEL_PANELS}-${MAX_TOP_LEVEL_PANELS} top-level Panels, got ${topLevel.length}`,
      });
    }
    const slots = topLevel.map((p) => p.slot);
    if (new Set(slots).size !== slots.length) {
      ctx.addIssue({ code: "custom", path: ["panels"], message: "two top-level Panels share a Slot" });
    }
    const ids = briefing.panels.map((p) => p.id);
    if (new Set(ids).size !== ids.length) {
      ctx.addIssue({ code: "custom", path: ["panels"], message: "Panel ids must be unique" });
    }
  });

export type Briefing = z.infer<typeof BriefingSchema>;
export type Panel = z.infer<typeof PanelSchema>;
export type Slot = z.infer<typeof SlotSchema>;
export type SourceItem = z.infer<typeof SourceItemSchema>;
export type ChartContent = z.infer<typeof ChartContentSchema>;
export type TimelineContent = z.infer<typeof TimelineContentSchema>;

export const BriefingRequestSchema = z
  .object({
    question: z
      .string()
      .transform((s) => s.trim())
      .pipe(z.string().min(1).max(MAX_QUESTION_LENGTH)),
    installId: z.uuid(),
  })
  .strict();

export type ErrorCode = "invalid_request" | "rate_limited" | "upstream_error";
