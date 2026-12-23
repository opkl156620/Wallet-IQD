/** Minimal typed helpers over D1 (SQLite). All values are bound parameters. */

export type Row = Record<string, unknown>;

export async function query<T extends Row = Row>(
  db: D1Database,
  sql: string,
  params: unknown[] = [],
): Promise<T[]> {
  const res = await db.prepare(sql).bind(...params).all<T>();
  return res.results ?? [];
}

export async function first<T extends Row = Row>(
  db: D1Database,
  sql: string,
  params: unknown[] = [],
): Promise<T | null> {
  const res = await db.prepare(sql).bind(...params).first<T>();
  return res ?? null;
}

export async function run(
  db: D1Database,
  sql: string,
  params: unknown[] = [],
): Promise<D1Result> {
  return db.prepare(sql).bind(...params).run();
}

/**
 * Run several statements as ONE D1 transaction (SQLite write lock).
 * Use for every financial mutation so partial writes are impossible.
 */
export function batch(db: D1Database, statements: D1PreparedStatement[]): Promise<D1Result[]> {
  return db.batch(statements);
}

export function stmt(db: D1Database, sql: string, params: unknown[] = []): D1PreparedStatement {
  return db.prepare(sql).bind(...params);
}

export const num = (v: unknown): number => Number(v ?? 0);
export const str = (v: unknown): string => (v == null ? "" : String(v));
export const bool = (v: unknown): boolean => v === true || v === 1 || v === "1";
