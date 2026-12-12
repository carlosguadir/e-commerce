import { Button, MenuItem, Paper, Stack, TextField } from '@mui/material';

interface ProductFiltersProps {
  name: string;
  category: string;
  minPrice: string;
  maxPrice: string;
  sort: string;
  categories: string[];
  onNameChange: (value: string) => void;
  onCategoryChange: (value: string) => void;
  onMinPriceChange: (value: string) => void;
  onMaxPriceChange: (value: string) => void;
  onSortChange: (value: string) => void;
  onClear: () => void;
}

export default function ProductFilters({
  name,
  category,
  minPrice,
  maxPrice,
  sort,
  categories,
  onNameChange,
  onCategoryChange,
  onMinPriceChange,
  onMaxPriceChange,
  onSortChange,
  onClear,
}: ProductFiltersProps) {
  return (
    <Paper sx={{ p: 2 }}>
      <Stack
        direction={{ xs: 'column', md: 'row' }}
        spacing={2}
        useFlexGap
        flexWrap="wrap"
      >
        <TextField
          label="Search products"
          value={name}
          onChange={(event) => onNameChange(event.target.value)}
          sx={{ flex: '2 1 220px' }}
        />
        <TextField
          select
          label="Category"
          value={category}
          onChange={(event) => onCategoryChange(event.target.value)}
          sx={{ flex: '1 1 160px' }}
        >
          <MenuItem value="">All categories</MenuItem>
          {categories.map((item) => (
            <MenuItem key={item} value={item}>
              {item}
            </MenuItem>
          ))}
        </TextField>
        <TextField
          label="Min price"
          type="number"
          value={minPrice}
          onChange={(event) => onMinPriceChange(event.target.value)}
          sx={{ flex: '1 1 120px' }}
        />
        <TextField
          label="Max price"
          type="number"
          value={maxPrice}
          onChange={(event) => onMaxPriceChange(event.target.value)}
          sx={{ flex: '1 1 120px' }}
        />
        <TextField
          select
          label="Sort"
          value={sort}
          onChange={(event) => onSortChange(event.target.value)}
          sx={{ flex: '1 1 160px' }}
        >
          <MenuItem value="name">Name A-Z</MenuItem>
          <MenuItem value="-price">Price high to low</MenuItem>
          <MenuItem value="price">Price low to high</MenuItem>
          <MenuItem value="-createdAt">Newest</MenuItem>
        </TextField>
        <Button onClick={onClear}>Clear</Button>
      </Stack>
    </Paper>
  );
}
