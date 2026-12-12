export interface TestUser {
  name: string;
  email: string;
  password: string;
}

const PASSWORD = 'E2ePassword123!';

export function uniqueUser(prefix: string): TestUser {
  const id = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
  return {
    name: `E2E ${prefix}`,
    email: `e2e-${prefix}-${id}@example.com`,
    password: PASSWORD,
  };
}
