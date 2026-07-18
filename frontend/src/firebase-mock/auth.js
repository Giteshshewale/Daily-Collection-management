const API_BASE_URL = 'http://localhost:8080/api';

class MockAuth {
  constructor() {
    this.currentUser = null;
    this.listeners = [];
    this.init();
  }

  init() {
    const cachedUser = localStorage.getItem('auth_user');
    if (cachedUser) {
      try {
        this.currentUser = JSON.parse(cachedUser);
      } catch (e) {
        this.currentUser = null;
      }
    }
  }

  setCurrentUser(user) {
    this.currentUser = user;
    if (user) {
      localStorage.setItem('auth_user', JSON.stringify(user));
    } else {
      localStorage.removeItem('auth_user');
      localStorage.removeItem('auth_token');
    }
    this.triggerListeners();
  }

  addListener(callback) {
    this.listeners.push(callback);
    // Call immediately with current state
    callback(this.currentUser);
    return () => {
      this.listeners = this.listeners.filter(cb => cb !== callback);
    };
  }

  triggerListeners() {
    this.listeners.forEach(cb => cb(this.currentUser));
  }
}

const authInstance = new MockAuth();

export function getAuth() {
  return authInstance;
}

export function onAuthStateChanged(auth, callback) {
  return auth.addListener(callback);
}

export async function signInWithEmailAndPassword(auth, email, password) {
  const usernameOrEmail = email.trim();
  const response = await fetch(`${API_BASE_URL}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ usernameOrEmail, password })
  });

  if (!response.ok) {
    const errorData = await response.json().catch(() => ({}));
    throw new Error(errorData.message || 'Login failed. Invalid username or password.');
  }

  const result = await response.json(); // ApiResponse<AuthResponse>
  const authResponse = result.data;
  
  localStorage.setItem('auth_token', authResponse.accessToken);
  
  const mappedUser = {
    uid: authResponse.user.id,
    email: authResponse.user.email,
    displayName: authResponse.user.fullName,
    role: authResponse.user.role.toLowerCase(),
    status: authResponse.user.status.toLowerCase(),
  };

  auth.setCurrentUser(mappedUser);
  return { user: mappedUser };
}

export async function createUserWithEmailAndPassword(auth, email, password) {
  // Generate a username from the email
  const username = email.split('@')[0] + '_' + Math.floor(Math.random() * 1000);
  const response = await fetch(`${API_BASE_URL}/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      username,
      email,
      fullName: username, // Temporary, will be updated via updateProfile
      password
    })
  });

  if (!response.ok) {
    const errorData = await response.json().catch(() => ({}));
    throw new Error(errorData.message || 'Registration failed.');
  }

  const result = await response.json(); // ApiResponse<AuthResponse>
  const authResponse = result.data;
  
  // Note: we don't save the registration token as active session if it is run by the admin
  // inside registerUser (secondaryAuth).
  const mappedUser = {
    uid: authResponse.user.id,
    email: authResponse.user.email,
    displayName: authResponse.user.fullName,
    role: authResponse.user.role.toLowerCase(),
    status: authResponse.user.status.toLowerCase(),
  };

  // If this is the main auth instance, set current user
  if (auth === authInstance) {
    localStorage.setItem('auth_token', authResponse.accessToken);
    auth.setCurrentUser(mappedUser);
  }

  return { user: mappedUser };
}

export function signOut(auth) {
  auth.setCurrentUser(null);
  return Promise.resolve();
}

export function updateProfile(user, profile) {
  if (user) {
    if (profile.displayName) {
      user.displayName = profile.displayName;
    }
    // Save updated user to local storage if it's the current user
    if (authInstance.currentUser && authInstance.currentUser.uid === user.uid) {
      authInstance.setCurrentUser({ ...authInstance.currentUser, ...user });
    }
  }
  return Promise.resolve();
}

export function sendPasswordResetEmail(auth, email) {
  console.log(`Password reset requested for: ${email}`);
  return Promise.resolve();
}

export function setPersistence(auth, persistence) {
  return Promise.resolve();
}

export const browserLocalPersistence = 'local';
export const browserSessionPersistence = 'session';
