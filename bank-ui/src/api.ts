import type { Account, Transaction, TransferResponse, ApiError } from './types';

const BASE = '/api';

let servedBy = 'unknown';
export const getLastServedBy = () => servedBy;

async function handle<T>(res: Response): Promise<T> {
  servedBy = res.headers.get('X-Served-By') ?? servedBy;
  if (!res.ok) {
    const err = (await res.json()) as ApiError;
    throw new Error(err.message ?? `Request failed: ${res.status}`);
  }
  return res.json() as Promise<T>;
}

export async function getAccounts(): Promise<Account[]> {
  return handle(await fetch(`${BASE}/accounts`));
}

export async function getTransactions(id: string): Promise<Transaction[]> {
  return handle(await fetch(`${BASE}/accounts/${id}/transactions`));
}

export async function transfer(
  fromAccountId: string,
  toAccountId: string,
  amount: number
): Promise<TransferResponse> {
  const res = await fetch(`${BASE}/transfers`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ fromAccountId, toAccountId, amount }),
  });
  return handle(res);
}