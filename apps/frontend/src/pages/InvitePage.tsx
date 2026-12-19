import { useState, type FormEvent } from 'react';
import { useParams } from 'react-router-dom';
import { acceptInvitation, getInvitation } from '../api/admin';
import Button from '../components/ui/Button';
import ErrorNotice from '../components/ui/ErrorNotice';
import Spinner from '../components/ui/Spinner';
import { inputClass } from '../components/ui/classes';
import { useAuth } from '../contexts/AuthContext';
import { useAsync } from '../hooks/useAsync';
import { errorMessage } from '../lib/errors';
import { supabase } from '../lib/supabase';

/**
 * Where an invitation email leads. The invited person signs in (Google, or a sign-in link sent to their email, which
 * also creates the account) with the invited address, then accepts and lands in their business's panel.
 */
export default function InvitePage() {
  const { token = '' } = useParams();
  const { user, isAuthenticated, loading, logout } = useAuth();
  const invitation = useAsync(() => getInvitation(token), `invite:${token}`);
  const [email, setEmail] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const back = window.location.href;

  const sendLink = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    const { error: authError } = await supabase.auth.signInWithOtp({ email: email.trim(), options: { emailRedirectTo: back } });
    setBusy(false);
    if (authError) setError(authError.message);
    else setNotice('Check your inbox: the sign-in link brings you back here.');
  };

  const google = async () => {
    setError(null);
    const { error: authError } = await supabase.auth.signInWithOAuth({ provider: 'google', options: { redirectTo: back } });
    if (authError) setError(authError.message);
  };

  const accept = async () => {
    setBusy(true);
    setError(null);
    try {
      await acceptInvitation(token);
      window.location.assign('/');
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <div className="flex min-h-dvh items-center justify-center bg-main-bg px-6 text-text-main">
      <div className="w-full max-w-[400px] rounded-3xl border border-hud-border bg-card-bg p-6">
        {(invitation.loading && !invitation.data) || loading ? (
          <Spinner />
        ) : invitation.error ? (
          <ErrorNotice message={invitation.error} />
        ) : (
          invitation.data && (
            <>
              <span className="material-symbols-outlined text-[36px] text-brand">mail</span>
              <h1 className="mt-2 font-display text-2xl font-extrabold">{invitation.data.businessName}</h1>
              <p className="mt-1 text-[14px] text-text-dimmed">You are invited to run this business's online booking.</p>

              {isAuthenticated ? (
                <div className="mt-6 space-y-3">
                  <p className="text-[14px]">
                    Signed in as <span className="font-semibold">{user?.email}</span>.
                  </p>
                  <Button block disabled={busy} onClick={accept}>
                    {busy ? 'Accepting…' : 'Accept and open my panel'}
                  </Button>
                  <Button block variant="ghost" onClick={logout}>
                    Use another account
                  </Button>
                </div>
              ) : (
                <div className="mt-6 space-y-4">
                  <p className="text-[13px] text-text-dimmed">Sign in with the email address the invitation was sent to.</p>
                  <Button block variant="soft" onClick={google}>
                    Continue with Google
                  </Button>
                  <form onSubmit={sendLink} className="space-y-3">
                    <input className={inputClass} type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="name@example.com" />
                    <Button type="submit" block disabled={busy}>
                      {busy ? 'Sending…' : 'Email me a sign-in link'}
                    </Button>
                  </form>
                  {notice && <p className="text-[13px] font-semibold text-emerald-500">{notice}</p>}
                </div>
              )}
              {error && <p className="mt-4 text-[13px] font-semibold text-danger">{error}</p>}
            </>
          )
        )}
      </div>
    </div>
  );
}
