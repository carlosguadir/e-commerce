import {
  Alert,
  Box,
  Button,
  Paper,
  Stack,
  Typography,
} from '@mui/material';
import { useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAppDispatch, useAppSelector } from '../app/hooks';
import {
  clearCart,
  removeItem,
  selectCartTotal,
  updateQuantity,
} from '../features/cart/cartSlice';
import { useCreateOrderMutation } from '../features/orders/ordersApi';
import { track } from '../shared/analytics/analytics';
import ErrorState from '../shared/components/ErrorState';
import { getProblemDetail } from '../shared/utils/errorMapper';
import { formatMoney } from '../shared/utils/money';

export default function CartPage() {
  const items = useAppSelector((state) => state.cart.items);
  const status = useAppSelector((state) => state.auth.status);
  const total = useAppSelector(selectCartTotal);
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const [createOrder, { isLoading }] = useCreateOrderMutation();
  const [checkoutError, setCheckoutError] = useState<unknown>(null);
  const idempotencyKey = useRef<string | null>(null);

  const problem = getProblemDetail(checkoutError);
  const conflicts = problem?.conflicts ?? [];

  const handleCheckout = async () => {
    if (status !== 'authenticated') {
      navigate('/login?returnTo=/cart');
      return;
    }
    if (items.length === 0) {
      return;
    }
    if (!idempotencyKey.current) {
      idempotencyKey.current = crypto.randomUUID();
    }
    const itemCount = items.reduce((sum, item) => sum + item.quantity, 0);
    setCheckoutError(null);
    track({ name: 'checkout_started', properties: { itemCount, total } });
    try {
      const order = await createOrder({
        idempotencyKey: idempotencyKey.current,
        items: items.map((item) => ({
          productId: item.productId,
          quantity: item.quantity,
        })),
      }).unwrap();
      track({
        name: 'order_placed',
        properties: { orderId: order.id, itemCount, total },
      });
      idempotencyKey.current = null;
      dispatch(clearCart());
      navigate('/orders');
    } catch (error) {
      setCheckoutError(error);
    }
  };

  const adjustToAvailable = () => {
    conflicts.forEach((conflict) => {
      if (conflict.available < 1) {
        dispatch(removeItem(conflict.productId));
      } else {
        dispatch(
          updateQuantity({
            productId: conflict.productId,
            quantity: conflict.available,
          }),
        );
      }
    });
    setCheckoutError(null);
  };

  if (items.length === 0) {
    return (
      <Stack spacing={3} alignItems="flex-start">
        <Typography component="h1" variant="h4">
          Cart
        </Typography>
        <Typography color="text.secondary">Your cart is empty.</Typography>
        <Button variant="contained" onClick={() => navigate('/products')}>
          Browse products
        </Button>
      </Stack>
    );
  }

  return (
    <Stack spacing={3}>
      <Typography component="h1" variant="h4">
        Cart
      </Typography>

      {checkoutError ? (
        <ErrorState
          error={checkoutError}
          onRetry={problem?.code === 'INSUFFICIENT_STOCK' ? undefined : handleCheckout}
        />
      ) : null}

      {conflicts.length > 0 && (
        <Alert severity="warning">
          <Stack spacing={1} alignItems="flex-start">
            <Typography>Some items changed while you were shopping:</Typography>
            <Box component="ul" sx={{ m: 0, pl: 2 }}>
              {conflicts.map((conflict) => (
                <li key={conflict.productId}>
                  {items.find((item) => item.productId === conflict.productId)?.name ??
                    `Product ${conflict.productId}`}
                  : requested {conflict.requested}, available {conflict.available}
                </li>
              ))}
            </Box>
            <Button size="small" onClick={adjustToAvailable}>
              Adjust quantities
            </Button>
          </Stack>
        </Alert>
      )}

      {items.map((item) => (
        <Paper key={item.productId} sx={{ p: 2 }}>
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={2}
            alignItems={{ xs: 'flex-start', sm: 'center' }}
          >
            <Box
              sx={{
                width: 72,
                height: 72,
                flexShrink: 0,
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                background: 'linear-gradient(135deg, #EFF6FF 0%, #DBEAFE 100%)',
                borderRadius: 1,
              }}
            >
              {item.imageUrl ? (
                <Box
                  component="img"
                  src={item.imageUrl}
                  alt={item.name}
                  sx={{ width: '100%', height: '100%', objectFit: 'cover', borderRadius: 1 }}
                />
              ) : (
                <Typography variant="h5" color="primary.dark">
                  {item.name.charAt(0)}
                </Typography>
              )}
            </Box>
            <Box sx={{ flex: 1 }}>
              <Typography component="h2" variant="h6">
                {item.name}
              </Typography>
              <Typography color="text.secondary">
                {formatMoney(item.price, item.currency)}
              </Typography>
            </Box>
            <Stack direction="row" spacing={1} alignItems="center">
              <Button
                size="small"
                disabled={item.quantity <= 1}
                onClick={() =>
                  dispatch(
                    updateQuantity({
                      productId: item.productId,
                      quantity: item.quantity - 1,
                    }),
                  )
                }
              >
                −
              </Button>
              <Typography>{item.quantity}</Typography>
              <Button
                size="small"
                disabled={item.quantity >= Math.min(99, item.stock ?? 99)}
                onClick={() =>
                  dispatch(
                    updateQuantity({
                      productId: item.productId,
                      quantity: item.quantity + 1,
                    }),
                  )
                }
              >
                +
              </Button>
            </Stack>
            <Typography sx={{ minWidth: 90, textAlign: 'right' }}>
              {formatMoney(item.price * item.quantity, item.currency)}
            </Typography>
            <Button color="error" onClick={() => dispatch(removeItem(item.productId))}>
              Remove
            </Button>
          </Stack>
        </Paper>
      ))}

      <Paper sx={{ p: 2 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} justifyContent="flex-end" spacing={2} alignItems="center">
          <Typography variant="h6">Total: {formatMoney(total, items[0]?.currency ?? 'USD')}</Typography>
          <Button variant="contained" disabled={isLoading} onClick={handleCheckout}>
            {isLoading
              ? 'Placing order…'
              : status === 'authenticated'
                ? 'Place order'
                : 'Sign in to checkout'}
          </Button>
        </Stack>
      </Paper>
    </Stack>
  );
}
