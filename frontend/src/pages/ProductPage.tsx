import {
  Box,
  Button,
  Chip,
  Divider,
  Link as MuiLink,
  Paper,
  Stack,
  Typography,
} from '@mui/material';
import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useAppDispatch } from '../app/hooks';
import { addItem } from '../features/cart/cartSlice';
import { useGetProductQuery } from '../features/products/productsApi';
import ErrorState from '../shared/components/ErrorState';
import PageLoader from '../shared/components/PageLoader';
import { formatMoney } from '../shared/utils/money';

export default function ProductPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const dispatch = useAppDispatch();
  const [added, setAdded] = useState(false);
  const productId = Number(id);
  const skip = Number.isNaN(productId);
  const { data: product, isLoading, isError, error, refetch } = useGetProductQuery(
    productId,
    { skip },
  );

  if (skip) {
    return <Typography component="h1" variant="h4">Product not found</Typography>;
  }
  if (isLoading) {
    return <PageLoader label="Loading product…" />;
  }
  if (isError || !product) {
    return <ErrorState error={error} onRetry={refetch} />;
  }

  return (
    <Stack spacing={3}>
      <Button sx={{ alignSelf: 'flex-start' }} onClick={() => navigate('/products')}>
        Back to products
      </Button>
      <Paper sx={{ p: 3 }}>
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={4}>
          <Box
            sx={{
              width: { xs: '100%', md: 320 },
              height: 260,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              background: 'linear-gradient(135deg, #EFF6FF 0%, #DBEAFE 100%)',
              borderRadius: 1,
              overflow: 'hidden',
            }}
          >
            {product.imageUrl ? (
              <Box
                component="img"
                src={product.imageUrl}
                alt={product.name}
                sx={{ width: '100%', height: '100%', objectFit: 'cover' }}
              />
            ) : (
              <Typography variant="h2" color="primary.dark">
                {product.name.charAt(0)}
              </Typography>
            )}
          </Box>
          <Stack spacing={2} sx={{ flex: 1 }}>
            <Stack direction="row" spacing={1}>
              <Chip label={product.category} size="small" />
              <Chip label={product.type} size="small" variant="outlined" />
              {!product.active && <Chip label="Inactive" size="small" color="warning" />}
            </Stack>
            <Typography component="h1" variant="h4">
              {product.name}
            </Typography>
            <Typography variant="h5">
              {formatMoney(product.price, product.currency)}
            </Typography>
            <Typography color="text.secondary">
              {product.stock > 0 ? `${product.stock} in stock` : 'Out of stock'}
            </Typography>
            <Divider />
            <Typography>{product.description}</Typography>
            {product.type === 'PHYSICAL' && product.weightKg != null && (
              <Typography color="text.secondary">
                Weight: {product.weightKg} kg
              </Typography>
            )}
            {product.type === 'DIGITAL' && product.downloadUrl && (
              <MuiLink href={product.downloadUrl} target="_blank" rel="noreferrer">
                Download after purchase
              </MuiLink>
            )}
            <Stack direction="row" spacing={2}>
              <Button
                variant="contained"
                disabled={product.stock <= 0 || !product.active}
                onClick={() => {
                  dispatch(
                    addItem({
                      productId: product.id,
                      name: product.name,
                      price: product.price,
                      currency: product.currency,
                      imageUrl: product.imageUrl,
                      stock: product.stock,
                      quantity: 1,
                    }),
                  );
                  setAdded(true);
                }}
              >
                {added ? 'Added to cart' : 'Add to cart'}
              </Button>
              <Button onClick={() => navigate('/cart')}>Go to cart</Button>
            </Stack>
          </Stack>
        </Stack>
      </Paper>
    </Stack>
  );
}
