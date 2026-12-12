import {
  Box,
  Button,
  Pagination,
  Skeleton,
  Stack,
  Typography,
} from '@mui/material';
import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import ProductCard from '../features/products/ProductCard';
import ProductFilters from '../features/products/ProductFilters';
import {
  useGetCategoriesQuery,
  useGetProductsQuery,
  type ProductListParams,
} from '../features/products/productsApi';
import ErrorState from '../shared/components/ErrorState';
import { useDebounce } from '../shared/hooks/useDebounce';

const PAGE_SIZE = 12;

export default function ProductsPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const urlName = searchParams.get('name') ?? '';
  const [nameInput, setNameInput] = useState(urlName);
  const debouncedName = useDebounce(nameInput, 300);
  const pendingParams = useRef<URLSearchParams | null>(null);

  useEffect(() => {
    pendingParams.current = null;
  }, [searchParams]);

  const latestParams = () =>
    new URLSearchParams(pendingParams.current ?? searchParams);

  const commitParams = (next: URLSearchParams) => {
    pendingParams.current = next;
    setSearchParams(next, { replace: true });
  };

  const page = Number.parseInt(searchParams.get('page') ?? '0', 10) || 0;
  const category = searchParams.get('category') ?? '';
  const minPrice = searchParams.get('minPrice') ?? '';
  const maxPrice = searchParams.get('maxPrice') ?? '';
  const sort = searchParams.get('sort') ?? 'name';

  useEffect(() => {
    if (debouncedName !== urlName) {
      // Back/forward navigation updates the URL; mirror it in the input.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setNameInput(urlName);
    }
    // Only URL changes should reset the draft input.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [urlName]);

  useEffect(() => {
    if (debouncedName === urlName || debouncedName !== nameInput) {
      return;
    }
    const next = new URLSearchParams(pendingParams.current ?? searchParams);
    if (debouncedName) {
      next.set('name', debouncedName);
    } else {
      next.delete('name');
    }
    next.set('page', '0');
    pendingParams.current = next;
    setSearchParams(next, { replace: true });
  }, [debouncedName, nameInput, urlName, searchParams, setSearchParams]);

  const query: ProductListParams = { page, size: PAGE_SIZE, sort };
  if (urlName.trim()) {
    query.name = urlName.trim();
  }
  if (category) {
    query.category = category;
  }
  if (minPrice !== '' && !Number.isNaN(Number(minPrice))) {
    query.minPrice = Number(minPrice);
  }
  if (maxPrice !== '' && !Number.isNaN(Number(maxPrice))) {
    query.maxPrice = Number(maxPrice);
  }

  const { data, isLoading, isError, error, refetch } = useGetProductsQuery(query);
  const { data: categories = [] } = useGetCategoriesQuery();

  const updateParam = (key: string, value: string) => {
    const next = latestParams();
    if (value) {
      next.set(key, value);
    } else {
      next.delete(key);
    }
    if (key !== 'page') {
      next.set('page', '0');
    }
    commitParams(next);
  };

  const clearFilters = () => {
    setNameInput('');
    commitParams(new URLSearchParams());
  };

  return (
    <Stack spacing={3}>
      <Typography component="h1" variant="h4">
        Products
      </Typography>
      <ProductFilters
        name={nameInput}
        category={category}
        minPrice={minPrice}
        maxPrice={maxPrice}
        sort={sort}
        categories={categories}
        onNameChange={setNameInput}
        onCategoryChange={(value) => updateParam('category', value)}
        onMinPriceChange={(value) => updateParam('minPrice', value)}
        onMaxPriceChange={(value) => updateParam('maxPrice', value)}
        onSortChange={(value) => updateParam('sort', value)}
        onClear={clearFilters}
      />

      {isLoading && (
        <Box
          sx={{
            display: 'grid',
            gridTemplateColumns: {
              xs: '1fr',
              sm: 'repeat(2, 1fr)',
              md: 'repeat(3, 1fr)',
            },
            gap: 2,
          }}
        >
          {Array.from({ length: 6 }).map((_, index) => (
            <Skeleton key={index} variant="rounded" height={280} />
          ))}
        </Box>
      )}

      {isError && <ErrorState error={error} onRetry={refetch} />}

      {data && data.items.length === 0 && (
        <Stack spacing={2} alignItems="flex-start">
          <Typography color="text.secondary">
            No products match these filters.
          </Typography>
          <Button onClick={clearFilters}>Clear filters</Button>
        </Stack>
      )}

      {data && data.items.length > 0 && (
        <>
          <Typography color="text.secondary">
            {data.totalElements} products
          </Typography>
          <Box
            sx={{
              display: 'grid',
              gridTemplateColumns: {
                xs: '1fr',
                sm: 'repeat(2, 1fr)',
                md: 'repeat(3, 1fr)',
              },
              gap: 2,
            }}
          >
            {data.items.map((product) => (
              <ProductCard key={product.id} product={product} />
            ))}
          </Box>
          {data.totalPages > 1 && (
            <Box sx={{ display: 'flex', justifyContent: 'center' }}>
              <Pagination
                count={data.totalPages}
                page={data.page + 1}
                onChange={(_, value) => updateParam('page', String(value - 1))}
              />
            </Box>
          )}
        </>
      )}
    </Stack>
  );
}
