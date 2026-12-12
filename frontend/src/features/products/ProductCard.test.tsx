import { screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { Product } from '../../shared/api/types';
import { renderWithProviders } from '../../test/renderWithProviders';
import ProductCard from './ProductCard';

const product: Product = {
  id: 1,
  name: 'Wireless Headphones',
  description: 'Noise cancelling headphones.',
  price: 129.99,
  currency: 'USD',
  category: 'electronics',
  stock: 25,
  type: 'PHYSICAL',
  weightKg: 0.35,
  active: true,
  version: 0,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-01T00:00:00Z',
};

describe('ProductCard', () => {
  it('renders the product summary', () => {
    renderWithProviders(<ProductCard product={product} />, { route: '/products' });

    expect(
      screen.getByRole('heading', { name: 'Wireless Headphones' }),
    ).toBeInTheDocument();
    expect(screen.getByText('$129.99')).toBeInTheDocument();
    expect(screen.getByText('electronics')).toBeInTheDocument();
    expect(screen.getByText('25 in stock')).toBeInTheDocument();
  });
});
