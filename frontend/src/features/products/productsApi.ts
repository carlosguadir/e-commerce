import { createApi } from '@reduxjs/toolkit/query/react';
import { baseQueryWithReauth } from '../../shared/api/baseQuery';
import type { PageResponse, Product } from '../../shared/api/types';

export interface ProductListParams {
  name?: string;
  category?: string;
  minPrice?: number;
  maxPrice?: number;
  page?: number;
  size?: number;
  sort?: string;
  includeInactive?: boolean;
}

function cleanParams(params: ProductListParams): Record<string, string | number | boolean> {
  const query: Record<string, string | number | boolean> = {
    page: params.page ?? 0,
    size: params.size ?? 12,
    sort: params.sort ?? 'name',
  };
  if (params.name?.trim()) {
    query.name = params.name.trim();
  }
  if (params.category) {
    query.category = params.category;
  }
  if (params.minPrice !== undefined) {
    query.minPrice = params.minPrice;
  }
  if (params.maxPrice !== undefined) {
    query.maxPrice = params.maxPrice;
  }
  if (params.includeInactive) {
    query.includeInactive = true;
  }
  return query;
}

export const productsApi = createApi({
  reducerPath: 'productsApi',
  baseQuery: baseQueryWithReauth,
  tagTypes: ['Product'],
  endpoints: (builder) => ({
    getProducts: builder.query<PageResponse<Product>, ProductListParams>({
      query: (params) => ({ url: '/products', params: cleanParams(params) }),
      providesTags: ['Product'],
    }),
    getProduct: builder.query<Product, number>({
      query: (id) => `/products/${id}`,
      providesTags: ['Product'],
    }),
    getCategories: builder.query<string[], void>({
      query: () => '/products/categories',
      providesTags: ['Product'],
    }),
  }),
});

export const { useGetProductsQuery, useGetProductQuery, useGetCategoriesQuery } =
  productsApi;
