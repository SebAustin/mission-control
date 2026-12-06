import { z } from "zod";
import {
  ChartKindSchema,
  MAX_AXIS_LABEL,
  MAX_CHART_POINTS,
  MAX_POINT_LABEL,
  MAX_TIMELINE_ENTRIES,
  MAX_TIMELINE_LABEL,
  MIN_CHART_POINTS,
  MIN_TIMELINE_ENTRIES,
  compareTimelineDates,
  parseTimelineDate,
  type ChartContent,
  type TimelineContent,
} from "./contract.js";

/** Chart and Timeline proposals as the model writes them, and their conversion to contract-valid content. */

export const CHART_FIELDS = {
  title: z.string().describe("What the chart shows, at most 8 words."),
  kind: ChartKindSchema.describe("bar to compare categories, line for a trend over time."),
  xLabel: z.string().describe("Horizontal axis label."),
  yLabel: z.string().describe("Vertical axis label, including the unit."),
  points: z.array(z.object({ label: z.string(), value: z.number() })).describe("In display order."),
};

export const TIMELINE_FIELDS = {
  title: z.string().describe("What the timeline covers, at most 8 words."),
  entries: z
    .array(
      z.object({
        date: z.string().describe("YYYY, YYYY-MM or YYYY-MM-DD; leading minus for BCE."),
        label: z.string().describe("What happened, at most 15 words."),
      }),
    )
    .describe("In chronological order."),
};

const ChartProposalSchema = z.object(CHART_FIELDS);
const TimelineProposalSchema = z.object(TIMELINE_FIELDS);

/** Prompt rules for when and how to propose a Chart or a Timeline. */
export const VISUAL_RULES = [
  `If the notes contain at least ${MIN_CHART_POINTS} comparable numbers in the same unit (amounts over time, sizes of things),`,
  `add one Chart Panel: a bar chart to compare categories or a line chart for a trend over time, ${MIN_CHART_POINTS}-${MAX_CHART_POINTS} points,`,
  "short point labels, axis labels that name the unit (for example \"Population (millions)\").",
  "Use only numbers stated in the research notes; never estimate or invent values. Otherwise set chart to null.",
  `If the notes describe at least ${MIN_TIMELINE_ENTRIES} dated events in a sequence (a history, a mission, a series of releases),`,
  `add one Timeline Panel of ${MIN_TIMELINE_ENTRIES}-${MAX_TIMELINE_ENTRIES} events in chronological order, each with a short label and a date`,
  "written as YYYY, YYYY-MM or YYYY-MM-DD (a leading minus sign for years BCE, for example -0500).",
  "Use only events and dates stated in the research notes. Otherwise set timeline to null.",
].join(" ");

/**
 * Turns the model's proposed chart into contract-valid content, or null when too little of it is usable:
 * non-finite values and blank labels are dropped, labels are shortened, and at most MAX_CHART_POINTS are kept.
 */
export const toChartContent = (chart: z.infer<typeof ChartProposalSchema>): ChartContent | null => {
  const points = chart.points
    .filter((p) => Number.isFinite(p.value) && p.label.trim().length > 0)
    .slice(0, MAX_CHART_POINTS)
    .map((p) => ({ label: p.label.trim().slice(0, MAX_POINT_LABEL), value: p.value }));
  const xLabel = chart.xLabel.trim().slice(0, MAX_AXIS_LABEL);
  const yLabel = chart.yLabel.trim().slice(0, MAX_AXIS_LABEL);
  if (points.length < MIN_CHART_POINTS || !xLabel || !yLabel || !chart.title.trim()) return null;
  return { kind: chart.kind, xLabel, yLabel, points };
};

/**
 * Turns the model's proposed timeline into contract-valid content, or null when fewer than 2 entries are usable:
 * entries with malformed dates or blank labels are dropped, the rest sorted chronologically (stable) and capped.
 */
export const toTimelineContent = (timeline: z.infer<typeof TimelineProposalSchema>): TimelineContent | null => {
  const entries = timeline.entries
    .map((e) => ({ date: e.date.trim(), label: e.label.trim().slice(0, MAX_TIMELINE_LABEL) }))
    .filter((e) => parseTimelineDate(e.date) !== null && e.label.length > 0)
    .sort((a, b) => compareTimelineDates(a.date, b.date))
    .slice(0, MAX_TIMELINE_ENTRIES);
  if (entries.length < MIN_TIMELINE_ENTRIES || !timeline.title.trim()) return null;
  return { entries };
};
