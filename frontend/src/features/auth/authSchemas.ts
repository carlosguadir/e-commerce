import { z } from 'zod';

const email = z
  .string()
  .min(1, 'Email is required')
  .email('Enter a valid email')
  .max(254, 'Email is too long');

export const loginSchema = z.object({
  email,
  password: z.string().min(1, 'Password is required'),
});

export type LoginValues = z.infer<typeof loginSchema>;

export const registerSchema = z
  .object({
    name: z
      .string()
      .min(2, 'Name must be at least 2 characters')
      .max(100, 'Name is too long'),
    email,
    password: z
      .string()
      .min(10, 'Password must be at least 10 characters')
      .max(72, 'Password is too long'),
    confirmPassword: z.string().min(1, 'Confirm your password'),
    acceptedPrivacyPolicy: z
      .boolean()
      .refine((accepted) => accepted, 'You must accept the privacy policy'),
  })
  .refine((values) => values.password === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Passwords do not match',
  });

export type RegisterValues = z.infer<typeof registerSchema>;

export const changePasswordSchema = z
  .object({
    currentPassword: z.string().min(1, 'Current password is required'),
    newPassword: z
      .string()
      .min(10, 'Password must be at least 10 characters')
      .max(72, 'Password is too long'),
    confirmPassword: z.string().min(1, 'Confirm your new password'),
  })
  .refine((values) => values.newPassword === values.confirmPassword, {
    path: ['confirmPassword'],
    message: 'Passwords do not match',
  });

export type ChangePasswordValues = z.infer<typeof changePasswordSchema>;
