import { test } from 'node:test';
import assert from 'node:assert/strict';
import { api, logout, session } from '../src/api.js';

test('logout replaces a stale CSRF token and clears the session only after server success', async () => {
  const originalFetch = globalThis.fetch;
  const calls = [];
  let token = 'old-token';
  let fail = false;
  globalThis.fetch = async (url, options = {}) => {
    calls.push({ url, options });
    if (url === '/api/auth/csrf') return Response.json({token, headerName:'X-CSRF-TOKEN'});
    if (url === '/api/auth/logout') {
      assert.equal(options.headers['X-CSRF-TOKEN'], 'new-token');
      if (fail) return Response.json({message:'server unavailable'}, {status:503});
      return new Response(null,{status:204});
    }
    return Response.json({});
  };
  try {
    await api('/test', {method:'POST'});
    token = 'new-token';
    session.user = {username:'admin'};
    fail = true;
    await assert.rejects(logout(), /server unavailable/);
    assert.equal(session.user.username, 'admin');
    fail = false;
    await logout();
    assert.equal(session.user, null);
    assert.deepEqual(calls.slice(-2).map(c=>c.url), ['/api/auth/csrf','/api/auth/logout']);
  } finally {globalThis.fetch = originalFetch; session.user = null;}
});
