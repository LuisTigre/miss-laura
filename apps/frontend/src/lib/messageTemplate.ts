export const PLACEHOLDERS = ['{firstName}', '{date}', '{time}', '{linkName}'] as const;

export interface SampleValues {
  firstName: string;
  date: string;
  time: string;
  linkName: string;
}

export const SAMPLE_VALUES: SampleValues = {
  firstName: 'Anna',
  date: 'Tuesday, 5 January',
  time: '10:00',
  linkName: 'Braids with Miss Laura',
};

/** The same single-pass replacement the server does when it sends the email; unknown placeholders stay as typed. */
export function renderTemplate(template: string, values: SampleValues = SAMPLE_VALUES): string {
  return template.replace(/\{(firstName|date|time|linkName)\}/g, (_, key: keyof SampleValues) => values[key]);
}
