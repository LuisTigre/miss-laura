import { createContext, useContext } from 'react';
import type { Me } from '../api/types';

/** The signed-in account as the backend sees it: the business it runs and whether it runs the platform. */
export const MeContext = createContext<Me | null>(null);

export function useMe(): Me | null {
  return useContext(MeContext);
}
