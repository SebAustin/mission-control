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
