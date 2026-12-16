import Placeholder from './Placeholder';

/** The page clients open from the Instagram or WhatsApp link. No account needed. */
export default function PublicBooking() {
  return (
    <div className="min-h-dvh bg-main-bg text-text-main">
      <header className="border-b border-hud-border bg-card-bg px-6 py-5 text-center">
        <h1 className="font-display text-2xl font-extrabold tracking-tight text-brand">Miss Laura</h1>
        <p className="mt-1 text-sm text-text-dimmed">Book your appointment</p>
      </header>
      <Placeholder
        title="Online booking"
        icon="event_available"
        description="Pick a service, choose a free time and confirm. Coming in the next step."
      />
    </div>
  );
}
