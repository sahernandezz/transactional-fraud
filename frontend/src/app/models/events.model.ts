export interface TransactionEvent {
  transactionId: string;
  userId: string;
  amount: number;
  currency: string;
  merchantName: string;
  merchantCategory: string;
  country: string;
  latitude: number;
  longitude: number;
  cardLast4: string;
  timestamp: string;
}

export interface FraudAlertEvent {
  alertId: string;
  transactionId: string;
  userId: string;
  riskLevel: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  riskScore: number;
  triggeredRules: string[];
  transactionAmount: number;
  country: string;
  detectedAt: string;
}

/** Raw shape from the REST /api/fraud-alerts endpoint */
export interface FraudAlertResponse {
  id: string;
  transactionId: string;
  userId: string;
  riskLevel: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  riskScore: number;
  triggeredRules: string; // JSON string from DB
  transactionAmount: number;
  country: string;
  detectedAt: string;
}

export interface TransactionResponse {
  transactionId: string;
  userId: string;
  amount: number;
  currency: string;
  merchantName: string;
  country: string;
  status: string;
  createdAt: string;
}
