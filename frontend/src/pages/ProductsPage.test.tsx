import { fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { renderWithProviders } from '../test/renderWithProviders';
import ProductsPage from './ProductsPage';

const product = {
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

function jsonResponse(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

function stubCatalogFetch(items = [product], total = items.length) {
  const fetchMock = vi.fn(async (input: RequestInfo | URL) => {
    const url =
      typeof input === 'string'
        ? input
        : input instanceof URL
          ? input.toString()
          : input.url;
    if (url.includes('/api/products/categories')) {
      return jsonResponse(['electronics', 'books']);
    }
    if (url.includes('/api/products')) {
      return jsonResponse({
        items,
        page: 0,
        size: 12,
        totalElements: total,
        totalPages: 1,
      });
    }
    return jsonResponse({}, 404);
  });
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

describe('ProductsPage', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('renders products from the API', async () => {
    stubCatalogFetch();
    renderWithProviders(<ProductsPage />, {
      route: '/products',
      auth: { status: 'unauthenticated' },
    });

    expect(await screen.findByText('Wireless Headphones')).toBeInTheDocument();
    expect(screen.getByText('1 products')).toBeInTheDocument();
    expect(screen.getByText('$129.99')).toBeInTheDocument();
  });

  it('sends URL filters to the API', async () => {
    const fetchMock = stubCatalogFetch();
    renderWithProviders(<ProductsPage />, {
      route: '/products?category=books&sort=-price',
      auth: { status: 'unauthenticated' },
    });

    await screen.findByText('Wireless Headphones');
    const productCall = fetchMock.mock.calls
      .map(([input]) =>
        typeof input === 'string'
          ? input
          : input instanceof URL
            ? input.toString()
            : input.url,
      )
      .find((url) => url.includes('/api/products?'));
    expect(productCall).toContain('category=books');
    expect(productCall).toContain('sort=-price');
  });

  it('keeps existing filters when another filter changes immediately', async () => {
    const fetchMock = stubCatalogFetch();
    renderWithProviders(<ProductsPage />, {
      route: '/products?category=books',
      auth: { status: 'unauthenticated' },
    });

    await screen.findByText('Wireless Headphones');

    fireEvent.change(screen.getByLabelText('Min price'), {
      target: { value: '40' },
    });
    fireEvent.change(screen.getByLabelText('Max price'), {
      target: { value: '60' },
    });

    await waitFor(() => {
      const urls = fetchMock.mock.calls.map(([input]) =>
        typeof input === 'string'
          ? input
          : input instanceof URL
            ? input.toString()
            : input.url,
      );
      const latest = urls.filter((url) => url.includes('/api/products?')).at(-1);
      expect(latest).toContain('category=books');
      expect(latest).toContain('minPrice=40');
      expect(latest).toContain('maxPrice=60');
    });
  });

  it('does not restore a pending search after clearing filters', async () => {
    const fetchMock = stubCatalogFetch();
    renderWithProviders(<ProductsPage />, {
      route: '/products',
      auth: { status: 'unauthenticated' },
    });

    await screen.findByText('Wireless Headphones');
    fireEvent.change(screen.getByLabelText('Search products'), {
      target: { value: 'Keyboard' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Clear', exact: true }));

    await new Promise((resolve) => setTimeout(resolve, 450));

    const urls = fetchMock.mock.calls.map(([input]) =>
      typeof input === 'string'
        ? input
        : input instanceof URL
          ? input.toString()
          : input.url,
    );
    expect(urls.some((url) => url.includes('name=Keyboard'))).toBe(false);
  });

  it('shows an empty state', async () => {
    stubCatalogFetch([], 0);
    renderWithProviders(<ProductsPage />, {
      route: '/products?name=missing',
      auth: { status: 'unauthenticated' },
    });

    expect(
      await screen.findByText('No products match these filters.'),
    ).toBeInTheDocument();
  });
});
