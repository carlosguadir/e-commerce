import { describe, expect, it } from 'vitest';
import { loginSchema, registerSchema } from './authSchemas';
import { safeReturnTo } from './returnTo';

describe('auth schemas', () => {
  it('accepts a valid login', () => {
    expect(
      loginSchema.safeParse({
        email: 'ada@example.com',
        password: 'correct-horse',
      }).success,
    ).toBe(true);
  });

  it('rejects an invalid email and empty password', () => {
    const result = loginSchema.safeParse({ email: 'nope', password: '' });
    expect(result.success).toBe(false);
  });

  it('rejects a registration password shorter than 10 characters', () => {
    const result = registerSchema.safeParse({
      name: 'Ada Lovelace',
      email: 'ada@example.com',
      password: 'short',
      confirmPassword: 'short',
      acceptedPrivacyPolicy: false,
    });
    expect(result.success).toBe(false);
  });

  it('rejects mismatched passwords', () => {
    const result = registerSchema.safeParse({
      name: 'Ada Lovelace',
      email: 'ada@example.com',
      password: 'correct-horse',
      confirmPassword: 'different-horse',
      acceptedPrivacyPolicy: false,
    });
    expect(result.success).toBe(false);
  });

  it('requires accepting the privacy policy', () => {
    const registration = {
      name: 'Ada Lovelace',
      email: 'ada@example.com',
      password: 'correct-horse',
      confirmPassword: 'correct-horse',
    };

    expect(
      registerSchema.safeParse({ ...registration, acceptedPrivacyPolicy: true }).success,
    ).toBe(true);

    const rejected = registerSchema.safeParse({
      ...registration,
      acceptedPrivacyPolicy: false,
    });
    expect(rejected.success).toBe(false);
    if (!rejected.success) {
      expect(rejected.error.issues[0].message).toBe(
        'You must accept the privacy policy',
      );
    }
  });
});

describe('safeReturnTo', () => {
  it('accepts internal paths', () => {
    expect(safeReturnTo('/orders?page=2')).toBe('/orders?page=2');
  });

  it('rejects external and protocol-relative paths', () => {
    expect(safeReturnTo('https://evil.example')).toBe('/');
    expect(safeReturnTo('//evil.example')).toBe('/');
    expect(safeReturnTo(null)).toBe('/');
  });
});
