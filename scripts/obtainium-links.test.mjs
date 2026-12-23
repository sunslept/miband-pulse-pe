import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { describe, expect, it } from 'vitest';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');

describe('MiBand Pulse Privacy Edition README scope', () => {
  const readmes = [
    readFileSync(join(root, 'README.md'), 'utf8'),
    readFileSync(join(root, 'README.zh-TW.md'), 'utf8'),
    readFileSync(join(root, 'README.zh-CN.md'), 'utf8'),
  ];

  it('identifies the dedicated Android Privacy Edition package in every language', () => {
    for (const readme of readmes) {
      expect(readme).toContain('dev.cmwang.mibandpulse.pe');
      expect(readme).toContain('LICENSE');
      expect(readme).toContain('CC BY-NC-SA 4.0');
    }
  });

  it('does not advertise upstream iOS distribution or original Obtainium app links', () => {
    for (const readme of readmes) {
      expect(readme).not.toMatch(/apps\\.obtainium\\.imranr\\.dev\\/redirect/i);
      expect(readme).not.toMatch(/altstore:\\/\\/source/i);
      expect(readme).not.toMatch(/AltStore|altstore-nightly-source/i);
    }
  });

  it('documents Android-only scope, encrypted local storage and full local data erasure', () => {
    for (const readme of readmes) {
      expect(readme).toMatch(/Android/i);
      expect(readme).toMatch(/SQLCipher/i);
      expect(readme).toMatch(/Keystore/i);
      expect(readme).toMatch(/erase|erasure|delete|删除|刪除/i);
      expect(readme).toContain('https://github.com/sunslept/miband-pulse-pe/actions');
    }
  });
});
