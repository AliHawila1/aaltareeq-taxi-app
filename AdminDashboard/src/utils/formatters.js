export function money(value) {
  return new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'LBP',
    maximumFractionDigits: 0
  }).format(Number(value));
}
