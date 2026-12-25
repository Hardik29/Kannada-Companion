import js from '@eslint/js';
import tsParser from '@typescript-eslint/parser';
import tsPlugin from '@typescript-eslint/eslint-plugin';

export default [
  { ignores: ['dist/**', 'dist-server/**', 'node_modules/**'] },
  js.configs.recommended,
  {
    files: ['**/*.{ts,tsx}'],
    languageOptions: { parser: tsParser, parserOptions: { ecmaVersion: 'latest', sourceType: 'module', ecmaFeatures: { jsx: true } }, globals: { console: 'readonly', window: 'readonly', document: 'readonly', navigator: 'readonly', fetch: 'readonly', MediaRecorder: 'readonly', Blob: 'readonly', FormData: 'readonly', URL: 'readonly', DOMException: 'readonly', atob: 'readonly', setTimeout: 'readonly', clearInterval: 'readonly', setInterval: 'readonly', process: 'readonly' } },
    plugins: { '@typescript-eslint': tsPlugin },
    rules: { ...tsPlugin.configs.recommended.rules, 'no-undef': 'off', 'no-unused-vars': 'off', '@typescript-eslint/no-unused-vars': ['error', { argsIgnorePattern: '^_' }] }
  },
  { files: ['vite.config.ts'], languageOptions: { globals: { process: 'readonly' } } }
];
