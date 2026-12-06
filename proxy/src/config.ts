import type { GeneratorConfig } from "./claude.js";

const EFFORTS = ["low", "medium", "high"] as const;

/** Reads proxy configuration from the environment. The API key itself is read by the SDK (ANTHROPIC_API_KEY). */
export function readConfig(env: NodeJS.ProcessEnv = process.env): GeneratorConfig {
  if (!env.ANTHROPIC_API_KEY) {
    throw new Error("ANTHROPIC_API_KEY is not set");
  }
  const effort = env.MISSION_CONTROL_EFFORT ?? "low";
  if (!EFFORTS.includes(effort as GeneratorConfig["effort"])) {
    throw new Error(`MISSION_CONTROL_EFFORT must be one of ${EFFORTS.join(", ")}`);
  }
  return {
    model: env.MISSION_CONTROL_MODEL ?? "claude-opus-5-5",
    effort: effort as GeneratorConfig["effort"],
  };
}
