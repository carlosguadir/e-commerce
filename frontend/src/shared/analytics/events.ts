export type AnalyticsEvent =
  | {
      name: 'product_viewed';
      properties: {
        productId: number;
        category: string;
        type: string;
        price: number;
      };
    }
  | {
      name: 'add_to_cart';
      properties: { productId: number; quantity: number };
    }
  | {
      name: 'checkout_started';
      properties: { itemCount: number; total: number };
    }
  | {
      name: 'order_placed';
      properties: { orderId: number; itemCount: number; total: number };
    }
  | {
      name: 'order_cancelled';
      properties: { orderId: number };
    };
