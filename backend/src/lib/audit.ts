import type { Env } from "../env";
import { createAdminClient } from "./supabase";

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
    const admin = createAdminClient(env);
    await admin.from("audit_log").insert({
      actor_id: actorId,
      action,
      target_type: targetType,
      target_id: targetId,
      metadata,
    });
  } catch {
    // Audit failure must not crash a request, but it is surfaced in logs.
    console.error("audit_log write failed", { action, targetId });
  }
}
