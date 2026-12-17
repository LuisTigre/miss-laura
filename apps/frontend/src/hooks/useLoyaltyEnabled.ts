import { getLoyaltyConfig } from '../api/owner';
import { useAsync } from './useAsync';

/** Whether the loyalty program is on. False until the answer arrives, so nothing about points flashes while it is off. */
export function useLoyaltyEnabled(): boolean {
  const config = useAsync(getLoyaltyConfig, 'loyalty-enabled');
  return config.data?.settings.enabled ?? false;
}
