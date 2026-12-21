import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { authApi, candidateApi, clearTokens, getRefreshToken, libraryApi, restoreTokens, setTokens } from '../services/api.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [candidate, setCandidate] = useState(null);
  const [libraries, setLibraries] = useState([]);
  const [libraryId, setLibraryId] = useState(null);
  const [ready, setReady] = useState(false);
  const [sessionMessage, setSessionMessage] = useState('');

  const hydrate = useCallback(async (tokens, accountType, revokeOnFailure = true) => {
    setTokens(tokens);
    try {
      const me = await authApi.me();
      const isCandidate = me.roles?.includes('CANDIDATE');
      if (accountType && (accountType === 'candidate' ? !isCandidate : isCandidate)) {
        throw new Error(accountType === 'candidate'
          ? 'This account is not a candidate account. Use staff sign-in instead.'
          : 'Candidates must use candidate sign-in.');
      }

      let candidateProfile = null;
      let assignedLibraries = [];
      let selectedLibraryId = me.libraryId || null;
      let startupMessage = '';
      if (isCandidate) {
        candidateProfile = await candidateApi.current();
        selectedLibraryId = candidateProfile.libraryId;
      } else if (me.roles?.includes('SUPER_ADMIN')) {
        try {
          const result = await libraryApi.list({ status: 'ACTIVE', page: 0, size: 100 });
          const rows = Array.isArray(result) ? result : result?.items || [];
          if (rows.length === 1) {
            [assignedLibraries[0]] = rows;
            selectedLibraryId = assignedLibraries[0].id;
          } else if (rows.length === 0) {
            startupMessage = 'You are signed in, but no active library exists yet. Create Supreme Library to finish setup.';
          } else {
            startupMessage = 'You are signed in, but multiple active libraries exist. This workspace is designed for one library; review library setup.';
          }
        } catch {
          startupMessage = 'You are signed in, but library setup could not be loaded. Open Library setup to retry.';
        }
      } else if (me.libraryId) {
        const assignedLibrary = await libraryApi.get(me.libraryId);
        assignedLibraries = [assignedLibrary];
      } else {
        throw new Error('This staff account is not assigned to a library.');
      }

      setUser(me);
      setLibraryId(selectedLibraryId);
      setCandidate(candidateProfile);
      setLibraries(assignedLibraries);
      setSessionMessage(startupMessage);
    } catch (error) {
      if (!revokeOnFailure) throw error;
      let revokeFailed = false;
      try {
        await authApi.logout(getRefreshToken() || tokens.refreshToken);
      } catch {
        revokeFailed = true;
      }
      clearTokens();
      if (revokeFailed) {
        throw new Error(`${error.message || 'Sign-in could not be completed.'} The server could not confirm session revocation.`);
      }
      throw error;
    }
  }, []);

  const login = useCallback(async (identifier, password, accountType = 'staff') => {
    const tokens = await authApi.login(identifier, password);
    try {
      await hydrate(tokens, accountType);
    } catch (error) {
      clearTokens();
      throw error;
    }
  }, [hydrate]);

  const logout = useCallback(async () => {
    const token = getRefreshToken();
    let logoutFailed = false;
    try {
      if (token) await authApi.logout(token);
    } catch {
      logoutFailed = true;
    } finally {
      clearTokens();
      setUser(null);
      setCandidate(null);
      setLibraries([]);
      setLibraryId(null);
      if (logoutFailed) setSessionMessage('Signed out of this browser, but the server could not confirm session revocation.');
    }
  }, []);

  useEffect(() => {
    const expired = () => {
      setUser(null);
      setCandidate(null);
      setLibraries([]);
      setLibraryId(null);
      setSessionMessage('Your session expired. Please sign in again.');
    };
    window.addEventListener('session-expired', expired);
    return () => window.removeEventListener('session-expired', expired);
  }, []);

  useEffect(() => {
    let active = true;
    const tokens = restoreTokens();
    if (!tokens) {
      setReady(true);
      return () => { active = false; };
    }
    hydrate(tokens, null, false)
      .catch(() => {
        if (active) {
          setSessionMessage('Your saved session could not be verified. Check your connection and sign in again if needed.');
        }
      })
      .finally(() => {
        if (active) setReady(true);
      });
    return () => { active = false; };
  }, [hydrate]);

  const value = useMemo(() => ({
    user, candidate, setCandidate, libraries, setLibraries, libraryId, setLibraryId, ready, login, logout,
    sessionMessage, clearSessionMessage: () => setSessionMessage('')
  }), [user, candidate, libraries, libraryId, ready, login, logout, sessionMessage]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used within AuthProvider.');
  return context;
}
