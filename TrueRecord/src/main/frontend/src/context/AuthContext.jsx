import { createContext, useContext, useEffect, useState, useCallback } from 'react';
import api, { tokenStore } from '../api/client';

const AuthContext = createContext(null);

function loadStoredSession() {
  const raw = localStorage.getItem('recordiq.session');
  if (!raw) return null;
  try {
    return JSON.parse(raw);
  } catch {
    return null;
  }
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadStoredSession);
  const [loading, setLoading] = useState(false);

  const applyAuthResponse = useCallback((data) => {
    tokenStore.set(data.accessToken, data.refreshToken);
    const nextSession = {
      userId: data.userId,
      email: data.email,
      fullName: data.fullName,
      organizationId: data.organizationId,
      organizationName: data.organizationName,
      roles: data.roles,
    };
    localStorage.setItem('recordiq.session', JSON.stringify(nextSession));
    setSession(nextSession);
  }, []);

  const login = useCallback(async (email, password, organizationSlug) => {
    setLoading(true);
    try {
      const { data } = await api.post('/auth/login', { email, password, organizationSlug });
      applyAuthResponse(data);
    } finally {
      setLoading(false);
    }
  }, [applyAuthResponse]);

  const signup = useCallback(async (payload) => {
    setLoading(true);
    try {
      const { data } = await api.post('/auth/signup', payload);
      applyAuthResponse(data);
    } finally {
      setLoading(false);
    }
  }, [applyAuthResponse]);

  const logout = useCallback(() => {
    tokenStore.clear();
    localStorage.removeItem('recordiq.session');
    setSession(null);
  }, []);

  const hasRole = useCallback((role) => session?.roles?.includes(role) ?? false, [session]);
  const hasAnyRole = useCallback((roles) => roles.some((r) => hasRole(r)), [hasRole]);

  return (
    <AuthContext.Provider value={{ session, loading, login, signup, logout, hasRole, hasAnyRole }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
