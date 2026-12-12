import { createSlice, type PayloadAction } from '@reduxjs/toolkit';
import type { User } from '../../shared/api/types';

export type AuthStatus = 'idle' | 'bootstrapping' | 'authenticated' | 'unauthenticated';

export interface AuthState {
  status: AuthStatus;
  accessToken: string | null;
  user: User | null;
}

export const initialAuthState: AuthState = {
  status: 'idle',
  accessToken: null,
  user: null,
};

const authSlice = createSlice({
  name: 'auth',
  initialState: initialAuthState,
  reducers: {
    startBootstrap(state) {
      state.status = 'bootstrapping';
    },
    setCredentials(state, action: PayloadAction<{ accessToken: string; user: User }>) {
      state.status = 'authenticated';
      state.accessToken = action.payload.accessToken;
      state.user = action.payload.user;
    },
    updateUser(state, action: PayloadAction<User>) {
      if (state.user) {
        state.user = action.payload;
      }
    },
    clearCredentials(state) {
      state.status = 'unauthenticated';
      state.accessToken = null;
      state.user = null;
    },
  },
});

export const {
  startBootstrap,
  setCredentials,
  updateUser,
  clearCredentials,
} = authSlice.actions;
export default authSlice.reducer;
