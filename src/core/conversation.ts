export type TurnKind = 'incoming' | 'reply';
export interface ConversationTurn { id: string; kind: TurnKind; original: string; translation: string; createdAt: number; }
export function makeTurn(kind: TurnKind, original: string, translation: string, now = Date.now()): ConversationTurn {
  return { id: `${now}-${Math.random().toString(36).slice(2, 8)}`, kind, original: original.trim(), translation: translation.trim(), createdAt: now };
}
export function appendTurn(turns: ConversationTurn[], turn: ConversationTurn): ConversationTurn[] { return [...turns, turn]; }
