import type { ButtonHTMLAttributes } from 'react';

type Variant = 'primary' | 'soft' | 'danger' | 'ghost';

const styles: Record<Variant, string> = {
  primary: 'bg-brand text-on-brand hover:opacity-90',
  soft: 'border border-hud-border bg-hover text-text-main hover:bg-hud-border',
  danger: 'border border-danger/30 bg-danger/10 text-danger hover:bg-danger/20',
  ghost: 'text-text-dimmed hover:bg-hover hover:text-text-main',
};

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: Variant;
  block?: boolean;
  small?: boolean;
}

export default function Button({ variant = 'primary', block = false, small = false, className = '', type = 'button', ...props }: ButtonProps) {
  return (
    <button
      type={type}
      className={`inline-flex items-center justify-center gap-1.5 rounded-xl font-bold transition-all active:scale-[0.98] disabled:pointer-events-none disabled:opacity-40 ${
        small ? 'h-9 px-3 text-[13px]' : 'h-11 px-4 text-[14px]'
      } ${block ? 'w-full' : ''} ${styles[variant]} ${className}`}
      {...props}
    />
  );
}
