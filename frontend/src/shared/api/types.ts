export type Role = 'USER' | 'ADMIN';
export type ProductType = 'PHYSICAL' | 'DIGITAL';
export type OrderStatus = 'CREATED' | 'CANCELLED';

export interface User {
  id: number;
  name: string;
  email: string;
  role: Role;
  mustChangePassword: boolean;
  privacyConsent: boolean;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
  user: User;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
  acceptedPrivacyPolicy?: boolean;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

export interface PageResponse<T> {
  items: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface FieldError {
  field: string;
  message: string;
}

export interface StockConflict {
  productId: number;
  requested: number;
  available: number;
}

export interface ProblemDetail {
  type?: string;
  title: string;
  status: number;
  detail?: string;
  code: string;
  correlationId: string;
  errors?: FieldError[];
  conflicts?: StockConflict[];
}

export interface Product {
  id: number;
  name: string;
  description: string;
  price: number;
  currency: string;
  category: string;
  stock: number;
  type: ProductType;
  weightKg?: number;
  downloadUrl?: string;
  imageUrl?: string;
  active: boolean;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface ProductRequest {
  name: string;
  description: string;
  price: number;
  category: string;
  stock: number;
  type: ProductType;
  weightKg?: number;
  downloadUrl?: string;
  imageUrl?: string;
  active?: boolean;
}

export interface OrderItem {
  productId: number;
  productName: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
}

export interface Order {
  id: number;
  status: OrderStatus;
  total: number;
  currency: string;
  createdAt: string;
  items: OrderItem[];
}

export interface CreateOrderRequest {
  items: Array<{
    productId: number;
    quantity: number;
  }>;
}
