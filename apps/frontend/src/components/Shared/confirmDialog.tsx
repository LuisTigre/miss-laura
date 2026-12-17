/**
 * The app's own confirmation window, in place of the browser's confirm(): a bottom sheet on phones and a
 * centred card on larger screens. `await confirmDialog({...})` resolves true on confirm, false on cancel,
 * Escape or a tap outside.
 */
import { createRoot } from 'react-dom/client';
import ConfirmWindow, { type ConfirmOptions } from './ConfirmWindow';

export type { ConfirmOptions };

export function confirmDialog(options: ConfirmOptions): Promise<boolean> {
  return new Promise((resolve) => {
    const host = document.createElement('div');
    document.body.appendChild(host);
    const root = createRoot(host);
    root.render(
      <ConfirmWindow
        {...options}
        onDone={(ok) => {
          root.unmount();
          host.remove();
          resolve(ok);
        }}
      />,
    );
  });
}
