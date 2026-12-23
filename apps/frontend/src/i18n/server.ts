import { t } from './index';
import { SERVER_MESSAGES, SERVER_PATTERNS } from './serverMessages';

/**
 * The server writes its messages in English. This shows them in the chosen language: a known message by its exact
 * text, one with values in it (a name, a number) by its pattern. A message not in the list is shown as it came.
 */
export function serverText(message: string): string {
  const key = SERVER_MESSAGES[message];
  if (key) return t(key);
  for (const { key: patternKey, re } of SERVER_PATTERNS) {
    const match = re.exec(message);
    if (match) return t(patternKey, { ...match.groups });
  }
  return message;
}

/** As {@link serverText}, for a value that may be missing. */
export function serverTextOrNull(message: string | null | undefined): string | null {
  return message ? serverText(message) : null;
}
