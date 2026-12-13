import { beforeEach, describe, expect, it, vi } from 'vitest';
import mixpanel from 'mixpanel-browser';

vi.mock('mixpanel-browser', () => ({
  default: {
    init: vi.fn(),
    identify: vi.fn(),
    track: vi.fn(),
    opt_in_tracking: vi.fn(),
    opt_out_tracking: vi.fn(),
    reset: vi.fn(),
  },
}));

const mp = vi.mocked(mixpanel);

function configure(enabled = true, token = 'test-token') {
  vi.stubEnv('VITE_ANALYTICS_ENABLED', String(enabled));
  vi.stubEnv('VITE_MIXPANEL_TOKEN', token);
}

async function loadAnalytics() {
  vi.resetModules();
  return import('./analytics');
}

describe('analytics', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.unstubAllEnvs();
  });

  it('does nothing when analytics is disabled', async () => {
    configure(false);
    const analytics = await loadAnalytics();

    analytics.enableAnalytics(7);
    analytics.track({
      name: 'add_to_cart',
      properties: { productId: 1, quantity: 1 },
    });

    expect(mp.init).not.toHaveBeenCalled();
    expect(mp.opt_in_tracking).not.toHaveBeenCalled();
    expect(mp.track).not.toHaveBeenCalled();
  });

  it('never initializes without consent', async () => {
    configure();
    const analytics = await loadAnalytics();

    analytics.track({ name: 'order_cancelled', properties: { orderId: 3 } });

    expect(mp.init).not.toHaveBeenCalled();
    expect(mp.track).not.toHaveBeenCalled();
  });

  it('initializes, identifies and tracks after consent', async () => {
    configure();
    const analytics = await loadAnalytics();

    analytics.enableAnalytics(7);
    analytics.track({
      name: 'product_viewed',
      properties: {
        productId: 3,
        category: 'books',
        type: 'PHYSICAL',
        price: 42,
      },
    });

    expect(mp.init).toHaveBeenCalledWith(
      'test-token',
      expect.objectContaining({ track_pageview: false }),
    );
    expect(mp.opt_in_tracking).toHaveBeenCalledTimes(1);
    expect(mp.identify).toHaveBeenCalledWith('7');
    expect(mp.track).toHaveBeenCalledWith('product_viewed', {
      productId: 3,
      category: 'books',
      type: 'PHYSICAL',
      price: 42,
    });
  });

  it('stops tracking and resets when consent is withdrawn', async () => {
    configure();
    const analytics = await loadAnalytics();

    analytics.enableAnalytics(7);
    analytics.disableAnalytics();
    analytics.track({ name: 'order_cancelled', properties: { orderId: 3 } });

    expect(mp.opt_out_tracking).toHaveBeenCalledTimes(1);
    expect(mp.reset).toHaveBeenCalledTimes(1);
    expect(mp.track).not.toHaveBeenCalled();
  });

  it('resumes tracking when consent is granted again', async () => {
    configure();
    const analytics = await loadAnalytics();

    analytics.enableAnalytics(7);
    analytics.disableAnalytics();
    analytics.enableAnalytics(7);
    analytics.track({ name: 'add_to_cart', properties: { productId: 5, quantity: 1 } });

    expect(mp.init).toHaveBeenCalledTimes(1);
    expect(mp.opt_in_tracking).toHaveBeenCalledTimes(2);
    expect(mp.identify).toHaveBeenCalledTimes(2);
    expect(mp.track).toHaveBeenCalledWith('add_to_cart', {
      productId: 5,
      quantity: 1,
    });
  });

  it('does not initialize without a token', async () => {
    configure(true, '');
    const analytics = await loadAnalytics();

    analytics.enableAnalytics(7);

    expect(mp.init).not.toHaveBeenCalled();
    expect(mp.opt_in_tracking).not.toHaveBeenCalled();
  });
});
