import { z } from "zod";

/** Mirrors /contract/README.md. The Kotlin app validates the same fixtures. */

export const MAX_QUESTION_LENGTH = 500;
export const MAX_PANELS = 12;

export const SlotSchema = z.enum(["center", "left", "right", "farLeft", "farRight", "below"]);

const nonBlank = (max: number) =>
  z
    .string()
    .max(max)
    .refine((s) => s.trim().length > 0, "must not be blank");

export const SummaryContentSchema = z.object({ text: nonBlank(4000) }).strict();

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
]);

export const BriefingSchema = z
  .object({
    id: nonBlank(64),
    question: nonBlank(MAX_QUESTION_LENGTH),
    createdAt: z.iso.datetime(),
    isSample: z.boolean(),
    panels: z.array(PanelSchema).min(1).max(MAX_PANELS),
  })
  .strict();

export type Briefing = z.infer<typeof BriefingSchema>;
export type Panel = z.infer<typeof PanelSchema>;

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
