import { describe, expect, it } from 'vitest';
import { appendTurn, makeTurn } from './conversation';

describe('conversation state helpers', () => {
  it('trims text and creates a timestamped turn', () => {
    const turn = makeTurn('incoming', '  ನಮಸ್ಕಾರ  ', '  नमस्ते  ', 123);
    expect(turn).toMatchObject({ kind: 'incoming', original: 'ನಮಸ್ಕಾರ', translation: 'नमस्ते', createdAt: 123 });
    expect(turn.id).toContain('123-');
  });
  it('appends a turn without mutating earlier history', () => {
    const first = makeTurn('incoming', 'ಅ', 'अ', 1);
    const second = makeTurn('reply', 'हाँ', 'ಹೌದು', 2);
    const history = [first];
    const next = appendTurn(history, second);
    expect(history).toHaveLength(1);
    expect(next).toEqual([first, second]);
  });
});
