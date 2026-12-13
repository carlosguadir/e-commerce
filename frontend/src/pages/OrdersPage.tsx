import {
  Button,
  Chip,
  Divider,
  Pagination,
  Paper,
  Stack,
  Typography,
} from '@mui/material';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { useAppSelector } from '../app/hooks';
import {
  useCancelOrderMutation,
  useGetMyOrdersQuery,
} from '../features/orders/ordersApi';
import { track } from '../shared/analytics/analytics';
import ErrorState from '../shared/components/ErrorState';
import PageLoader from '../shared/components/PageLoader';
import { formatMoney } from '../shared/utils/money';

const PAGE_SIZE = 10;

function formatDate(value: string): string {
  return new Intl.DateTimeFormat('en-US', {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(new Date(value));
}

export default function OrdersPage() {
  const navigate = useNavigate();
  const user = useAppSelector((state) => state.auth.user);
  const [page, setPage] = useState(0);
  const [cancelError, setCancelError] = useState<unknown>(null);
  const { data, isLoading, isError, error, refetch } = useGetMyOrdersQuery({
    page,
    size: PAGE_SIZE,
  });
  const [cancelOrder, { isLoading: cancelling }] = useCancelOrderMutation();

  const handleCancel = async (orderId: number) => {
    setCancelError(null);
    try {
      await cancelOrder(orderId).unwrap();
      track({ name: 'order_cancelled', properties: { orderId } });
    } catch (cancelFailure) {
      setCancelError(cancelFailure);
    }
  };

  return (
    <Stack spacing={3}>
      <Stack direction="row" alignItems="center" spacing={2}>
        <Typography component="h1" variant="h4">
          Orders
        </Typography>
        {user && <Typography color="text.secondary">{user.email}</Typography>}
      </Stack>

      {cancelError ? <ErrorState error={cancelError} /> : null}

      {isLoading && <PageLoader label="Loading orders…" />}

      {isError && <ErrorState error={error} onRetry={refetch} />}

      {data && data.items.length === 0 && (
        <Stack spacing={2} alignItems="flex-start">
          <Typography color="text.secondary">
            You have not placed any orders yet.
          </Typography>
          <Button variant="contained" onClick={() => navigate('/products')}>
            Browse products
          </Button>
        </Stack>
      )}

      {data?.items.map((order) => (
        <Paper key={order.id} sx={{ p: 2 }}>
          <Stack spacing={2}>
            <Stack
              direction={{ xs: 'column', sm: 'row' }}
              justifyContent="space-between"
              spacing={1}
            >
              <Stack direction="row" spacing={1} alignItems="center">
                <Typography component="h2" variant="h6">
                  Order #{order.id}
                </Typography>
                <Chip
                  size="small"
                  label={order.status}
                  color={order.status === 'CANCELLED' ? 'default' : 'success'}
                />
              </Stack>
              <Typography color="text.secondary">
                {formatDate(order.createdAt)}
              </Typography>
            </Stack>

            <Divider />

            <Stack spacing={1}>
              {order.items.map((item) => (
                <Stack
                  key={item.productId}
                  direction="row"
                  justifyContent="space-between"
                  spacing={2}
                >
                  <Typography>
                    {item.productName} × {item.quantity}
                  </Typography>
                  <Typography>
                    {formatMoney(item.subtotal, order.currency)}
                  </Typography>
                </Stack>
              ))}
            </Stack>

            <Divider />

            <Stack
              direction={{ xs: 'column', sm: 'row' }}
              justifyContent="space-between"
              spacing={2}
              alignItems={{ xs: 'flex-start', sm: 'center' }}
            >
              <Typography variant="h6">
                Total: {formatMoney(order.total, order.currency)}
              </Typography>
              {order.status === 'CREATED' && (
                <Button
                  color="error"
                  variant="outlined"
                  disabled={cancelling}
                  onClick={() => handleCancel(order.id)}
                >
                  Cancel order
                </Button>
              )}
            </Stack>
          </Stack>
        </Paper>
      ))}

      {data && data.totalPages > 1 && (
        <Pagination
          sx={{ alignSelf: 'center' }}
          count={data.totalPages}
          page={page + 1}
          onChange={(_, value) => setPage(value - 1)}
        />
      )}
    </Stack>
  );
}
