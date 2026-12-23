import type { Env } from "../env";
import { run } from "./d1";
import { newId, nowIso } from "./password";

/** Append-only audit trail. Never update or delete audit rows. */
export async function logAudit(
  env: Env,
  actorId: string | null,
  action: string,
  targetType: string | null,
  targetId: string | null,
  metadata: Record<string, unknown> = {},
): Promise<void> {
  try {
    await run(
      env.DB,
      "INSERT INTO audit_log (id, actor_id, action, target_type, target_id, metadata, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
      [newId(), actorId, action, targetType, targetId, JSON.stringify(metadata), nowIso()],
    );
  } catch {
    console.error("audit_log write failed", { action, targetId });
  }
}
