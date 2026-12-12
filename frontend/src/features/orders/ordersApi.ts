import { createApi } from '@reduxjs/toolkit/query/react';
import { baseQueryWithReauth } from '../../shared/api/baseQuery';
import type { Order, PageResponse } from '../../shared/api/types';

export interface CreateOrderArgs {
  idempotencyKey: string;
  items: Array<{ productId: number; quantity: number }>;
}

export const ordersApi = createApi({
  reducerPath: 'ordersApi',
  baseQuery: baseQueryWithReauth,
  tagTypes: ['Orders'],
  endpoints: (builder) => ({
    createOrder: builder.mutation<Order, CreateOrderArgs>({
      query: ({ idempotencyKey, items }) => ({
        url: '/orders',
        method: 'POST',
        body: { items },
        headers: { 'Idempotency-Key': idempotencyKey },
      }),
      invalidatesTags: ['Orders'],
    }),
    getMyOrders: builder.query<
      PageResponse<Order>,
      { page?: number; size?: number }
    >({
      query: (params) => ({ url: '/orders/me', params }),
      providesTags: ['Orders'],
    }),
    getOrder: builder.query<Order, number>({
      query: (id) => `/orders/${id}`,
      providesTags: ['Orders'],
    }),
    cancelOrder: builder.mutation<Order, number>({
      query: (id) => ({ url: `/orders/${id}/cancel`, method: 'POST' }),
      invalidatesTags: ['Orders'],
    }),
  }),
});

export const {
  useCreateOrderMutation,
  useGetMyOrdersQuery,
  useGetOrderQuery,
  useCancelOrderMutation,
} = ordersApi;
