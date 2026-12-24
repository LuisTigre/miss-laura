import Field from './Field';
import { inputClass } from './classes';

/** A list of readable choices; a value set before that is not in the list stays as one more choice. */
export default function ChoiceField({
  label,
  hint,
  value,
  choices,
  format,
  onChange,
}: {
  label: string;
  hint?: string;
  value: number;
  choices: number[];
  format: (n: number) => string;
  onChange: (n: number) => void;
}) {
  const all = [...new Set([...choices, value])].sort((a, b) => a - b);
  return (
    <Field label={label} hint={hint}>
      <select className={inputClass} value={value} onChange={(e) => onChange(Number(e.target.value))}>
        {all.map((n) => (
          <option key={n} value={n}>
            {format(n)}
          </option>
        ))}
      </select>
    </Field>
  );
}
