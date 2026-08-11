export interface Account {
  id: string;
  ownerName: string;
  type: 'CHECKING' | 'SAVINGS';
  balance: number;
  currency: string;
}

export interface Transaction {
  id: string;
  accountId: string;
  type: 'DEBIT' | 'CREDIT';
  amount: number;
  description: string;
  timestamp: string;
}

export interface TransferResponse {
  status: string;
  transactions: Transaction[];
}

export interface ApiError {
  status: number;
  error: string;
  message: string;
  timestamp: string;
}