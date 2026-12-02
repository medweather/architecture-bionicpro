import React, { useCallback, useEffect, useState } from 'react';

const AUTH_BASE = process.env.REACT_APP_AUTH_URL ?? '';

type CurrentUser = {
  subject: string;
  username: string;
  roles: string[];
};

type Profile = {
  subject: string;
  username: string | null;
  email: string | null;
  firstName: string | null;
  lastName: string | null;
  displayName: string | null;
  avatarUrl: string | null;
  consentGivenAt: string;
};

type ProfileStatus = {
  consentRequired: boolean;
  profile: Profile | null;
};

const filenameFrom = (header: string | null): string => {
  if (!header) {
    return 'bionicpro-report.csv';
  }
  const match = /filename="?([^";]+)"?/i.exec(header);
  return match?.[1] ?? 'bionicpro-report.csv';
};

const ReportPage: React.FC = () => {
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [profileStatus, setProfileStatus] = useState<ProfileStatus | null>(null);
  const [initializing, setInitializing] = useState(true);
  const [loading, setLoading] = useState(false);
  const [consentLoading, setConsentLoading] = useState(false);
  const [consentDeclined, setConsentDeclined] = useState(false);
  const [consentError, setConsentError] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const loadCurrentUser = useCallback(async () => {
    setInitializing(true);
    setError(null);
    try {
      const response = await fetch(`${AUTH_BASE}/api/auth/me`, {
        credentials: 'include',
      });

      if (response.status === 401) {
        setUser(null);
        return;
      }
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      setUser((await response.json()) as CurrentUser);

      const statusResponse = await fetch(`${AUTH_BASE}/api/profile/status`, {
        credentials: 'include',
      });
      if (statusResponse.status === 401) {
        setUser(null);
        return;
      }
      if (statusResponse.ok) {
        setProfileStatus((await statusResponse.json()) as ProfileStatus);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to load the session');
    } finally {
      setInitializing(false);
    }
  }, []);

  useEffect(() => {
    void loadCurrentUser();
  }, [loadCurrentUser]);

  const login = (idp?: string) => {
    const query = idp ? `?idp=${encodeURIComponent(idp)}` : '';
    window.location.assign(`${AUTH_BASE}/api/auth/login${query}`);
  };

  const logout = async () => {
    try {
      await fetch(`${AUTH_BASE}/api/auth/logout`, {
        method: 'POST',
        credentials: 'include',
      });
    } finally {
      setUser(null);
      setProfileStatus(null);
      setConsentDeclined(false);
      setConsentError(null);
    }
  };

  const allowProfile = async () => {
    setConsentLoading(true);
    setConsentError(null);
    try {
      const response = await fetch(`${AUTH_BASE}/api/profile/consent`, {
        method: 'POST',
        credentials: 'include',
      });
      if (response.status === 401) {
        setUser(null);
        return;
      }
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }
      const profile = (await response.json()) as Profile;
      setProfileStatus({ consentRequired: false, profile });
      setConsentDeclined(false);
    } catch (err) {
      setConsentError(err instanceof Error ? err.message : 'Unable to save profile');
    } finally {
      setConsentLoading(false);
    }
  };

  const declineProfile = () => {
    setConsentDeclined(true);
  };

  const downloadReport = async () => {
    setLoading(true);
    setError(null);

    try {
      const response = await fetch(`${AUTH_BASE}/api/reports`, {
        credentials: 'include',
      });

      if (response.status === 401) {
        setUser(null);
        return;
      }
      if (!response.ok) {
        throw new Error(`HTTP ${response.status}`);
      }

      const blob = await response.blob();
      const filename = filenameFrom(response.headers.get('Content-Disposition'));
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');

      link.href = url;
      link.download = filename;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to download the report');
    } finally {
      setLoading(false);
    }
  };

  if (initializing) {
    return <div className="flex min-h-screen items-center justify-center bg-gray-100">Loading...</div>;
  }

  if (!user) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center bg-gray-100">
        <div className="rounded-lg bg-white p-8 shadow-md">
          <h1 className="mb-2 text-2xl font-bold">BionicPRO</h1>
          <p className="mb-6 text-gray-600">Sign in to access your prosthesis reports.</p>
          <div className="flex flex-col gap-3">
            <button
              type="button"
              onClick={() => login('yandex')}
              className="rounded bg-red-500 px-4 py-2 text-white hover:bg-red-600"
            >
              Войти через Яндекс ID
            </button>
            <button
              type="button"
              onClick={() => login()}
              className="rounded border border-gray-300 px-4 py-2 text-gray-700 hover:bg-gray-50"
            >
              Войти по логину и паролю
            </button>
          </div>
          {error && (
            <div className="mt-4 rounded bg-red-100 p-4 text-red-700">{error}</div>
          )}
        </div>
      </div>
    );
  }

  if (profileStatus === null) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-gray-100">
        {error ?? 'Loading profile...'}
      </div>
    );
  }

  if (profileStatus.consentRequired) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center bg-gray-100">
        <div className="w-full max-w-lg rounded-lg bg-white p-8 shadow-md">
          <h1 className="mb-3 text-2xl font-bold">Разрешение на использование данных</h1>
          <p className="mb-3 text-gray-600">
            Сервис BionicPRO получает из Яндекс ID данные профиля: имя, email и логин.
            Они используются для отображения отчётов и персонализации.
          </p>
          <p className="mb-6 text-gray-600">
            Разрешить использование данных профиля?
          </p>
          <div className="flex gap-3">
            <button
              type="button"
              onClick={allowProfile}
              disabled={consentLoading}
              className={`rounded bg-blue-500 px-4 py-2 text-white hover:bg-blue-600 ${
                consentLoading ? 'cursor-not-allowed opacity-50' : ''
              }`}
            >
              {consentLoading ? 'Сохраняем...' : 'Разрешить'}
            </button>
            <button
              type="button"
              onClick={declineProfile}
              className="rounded border border-gray-300 px-4 py-2 text-gray-700 hover:bg-gray-50"
            >
              Отказаться
            </button>
          </div>
          {consentDeclined && (
            <div className="mt-4 rounded bg-amber-100 p-4 text-amber-800">
              Без разрешения данные профиля не сохраняются. Разрешение можно дать позже.
            </div>
          )}
          {consentError && (
            <div className="mt-4 rounded bg-red-100 p-4 text-red-700">{consentError}</div>
          )}
        </div>
      </div>
    );
  }

  const profile = profileStatus.profile;

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-gray-100">
      <div className="w-full max-w-lg rounded-lg bg-white p-8 shadow-md">
        <h1 className="mb-2 text-2xl font-bold">Usage Reports</h1>
        <p className="mb-6 text-gray-600">
          Signed in as{' '}
          <span className="font-medium">
            {profile?.displayName || user.username}
          </span>
        </p>

        <div className="mb-6 rounded bg-gray-50 p-4 text-sm text-gray-700">
          <div>
            <span className="font-medium">Subject:</span> {user.subject}
          </div>
          <div>
            <span className="font-medium">Roles:</span> {user.roles.join(', ') || 'none'}
          </div>
          {profile?.email && (
            <div>
              <span className="font-medium">Email:</span> {profile.email}
            </div>
          )}
          {profile?.username && (
            <div>
              <span className="font-medium">Яндекс ID:</span> {profile.username}
            </div>
          )}
        </div>

        <div className="flex gap-3">
          <button
            type="button"
            onClick={downloadReport}
            disabled={loading}
            className={`rounded bg-blue-500 px-4 py-2 text-white hover:bg-blue-600 ${
              loading ? 'cursor-not-allowed opacity-50' : ''
            }`}
          >
            {loading ? 'Generating Report...' : 'Download Report'}
          </button>
          <button
            type="button"
            onClick={logout}
            className="rounded border border-gray-300 px-4 py-2 text-gray-700 hover:bg-gray-50"
          >
            Logout
          </button>
        </div>

        {error && (
          <div className="mt-4 rounded bg-red-100 p-4 text-red-700">{error}</div>
        )}
      </div>
    </div>
  );
};

export default ReportPage;
