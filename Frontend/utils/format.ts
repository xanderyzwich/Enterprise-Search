// How values are shown to the shopper. Plain TypeScript, no Vue.

export const formatPrice = (value: number): string =>
  new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(value)

export const brandTypeLabel = (value: string): string => (value === 'OEM' ? 'OEM' : 'Aftermarket')
