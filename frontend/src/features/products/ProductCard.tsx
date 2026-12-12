import {
  Box,
  Card,
  CardActionArea,
  CardContent,
  Chip,
  Stack,
  Typography,
} from '@mui/material';
import { useNavigate } from 'react-router-dom';
import type { Product } from '../../shared/api/types';
import { formatMoney } from '../../shared/utils/money';

export default function ProductCard({ product }: { product: Product }) {
  const navigate = useNavigate();

  return (
    <Card sx={{ height: '100%' }}>
      <CardActionArea
        onClick={() => navigate(`/products/${product.id}`)}
        sx={{ height: '100%', alignItems: 'stretch' }}
      >
        {product.imageUrl ? (
          <Box
            component="img"
            src={product.imageUrl}
            alt={product.name}
            sx={{ width: '100%', height: 150, objectFit: 'cover' }}
          />
        ) : (
          <Box
            sx={{
              height: 150,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              background: 'linear-gradient(135deg, #EFF6FF 0%, #DBEAFE 100%)',
            }}
          >
            <Typography variant="h3" color="primary.dark">
              {product.name.charAt(0)}
            </Typography>
          </Box>
        )}
        <CardContent>
          <Stack spacing={1}>
            <Stack direction="row" spacing={1} alignItems="center">
              <Chip size="small" label={product.category} />
              <Chip size="small" variant="outlined" label={product.type} />
            </Stack>
            <Typography component="h2" variant="h6">
              {product.name}
            </Typography>
            <Typography color="text.secondary" variant="body2">
              {formatMoney(product.price, product.currency)}
            </Typography>
            <Typography color="text.secondary" variant="body2">
              {product.stock > 0 ? `${product.stock} in stock` : 'Out of stock'}
            </Typography>
          </Stack>
        </CardContent>
      </CardActionArea>
    </Card>
  );
}
