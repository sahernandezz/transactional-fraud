import { Injectable, signal, computed, NgZone, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { RxStomp, RxStompConfig } from '@stomp/rx-stomp';
import { TransactionEvent, FraudAlertEvent, TransactionResponse, FraudAlertResponse } from '../models/events.model';
import { environment } from '../../environments/environment';

@Injectable({ providedIn: 'root' })
export class WebSocketService {
  private rxStomp!: RxStomp;
  private readonly zone = inject(NgZone);
  private readonly http = inject(HttpClient);

  // Reactive state with signals
  readonly transactions = signal<TransactionEvent[]>([]);
  readonly fraudAlerts = signal<FraudAlertEvent[]>([]);
  readonly connected = signal(false);
  readonly txPerSecond = signal(0);

  // Computed stats
  readonly totalTransactions = computed(() => this.transactions().length);
  readonly totalAlerts = computed(() => this.fraudAlerts().length);
  readonly criticalAlerts = computed(() =>
    this.fraudAlerts().filter(a => a.riskLevel === 'CRITICAL').length
  );

  private txTimestamps: number[] = [];
  private pollingInterval: any;

  constructor() {
    this.loadInitialData();
    this.initWebSocket();
    this.startThroughputTracker();
    this.startPolling();
  }

  /** Load existing data from REST API */
  private loadInitialData(): void {
    this.http.get<TransactionResponse[]>(`${environment.apiUrl}/transactions`).subscribe({
      next: (txs) => {
        const events: TransactionEvent[] = txs.map(tx => ({
          transactionId: tx.transactionId,
          userId: tx.userId,
          amount: tx.amount,
          currency: tx.currency,
          merchantName: tx.merchantName,
          merchantCategory: '',
          country: tx.country,
          latitude: 0,
          longitude: 0,
          cardLast4: '',
          timestamp: tx.createdAt,
        }));
        this.transactions.set(events);
      },
      error: (err) => console.warn('Failed to load transactions:', err),
    });

    this.http.get<FraudAlertResponse[]>(`${environment.apiUrl}/fraud-alerts`).subscribe({
      next: (raw) => {
        const alerts: FraudAlertEvent[] = raw.map(a => ({
          alertId: a.id,
          transactionId: a.transactionId,
          userId: a.userId,
          riskLevel: a.riskLevel,
          riskScore: a.riskScore,
          triggeredRules: this.parseRules(a.triggeredRules),
          transactionAmount: a.transactionAmount,
          country: a.country,
          detectedAt: a.detectedAt,
        }));
        this.fraudAlerts.set(alerts);
      },
      error: (err) => console.warn('Failed to load fraud alerts:', err),
    });
  }

  private parseRules(raw: string | string[]): string[] {
    if (Array.isArray(raw)) return raw;
    try { return JSON.parse(raw); } catch { return [String(raw)]; }
  }

  /** Poll REST API every 3 seconds as fallback when WebSocket isn't connected */
  private startPolling(): void {
    this.pollingInterval = setInterval(() => {
      if (!this.connected()) {
        this.loadInitialData();
      }
    }, 3000);
  }

  private initWebSocket(): void {
    try {
      // Build native WebSocket URL (no SockJS dependency)
      const loc = window.location;
      const wsProtocol = loc.protocol === 'https:' ? 'wss:' : 'ws:';
      const wsBase = environment.wsUrl.startsWith('/')
        ? `${wsProtocol}//${loc.host}${environment.wsUrl}`
        : environment.wsUrl.replace(/^http/, 'ws');

      // STOMP over native WebSocket: append /websocket for Spring's raw WS endpoint
      const brokerUrl = `${wsBase}/websocket`;

      this.rxStomp = new RxStomp();

      const config: RxStompConfig = {
        brokerURL: brokerUrl,
        heartbeatIncoming: 0,
        heartbeatOutgoing: 20000,
        reconnectDelay: 5000,
        debug: (msg: string) => {
          if (msg.includes('CONNECTED') || msg.includes('ERROR')) {
            console.log('STOMP:', msg);
          }
        },
      };
      this.rxStomp.configure(config);
      this.rxStomp.activate();

      this.rxStomp.connected$.subscribe(() => {
        this.zone.run(() => this.connected.set(true));
        console.log('✅ WebSocket connected');
      });

      this.rxStomp.stompErrors$.subscribe(frame => {
        this.zone.run(() => this.connected.set(false));
        console.error('❌ STOMP error:', frame);
      });

      this.rxStomp.webSocketErrors$.subscribe(_evt => {
        this.zone.run(() => this.connected.set(false));
      });

      this.rxStomp.watch('/topic/transactions').subscribe(message => {
        const tx: TransactionEvent = JSON.parse(message.body);
        this.zone.run(() => {
          this.transactions.update(list => {
            // Deduplicate by transactionId
            if (list.some(t => t.transactionId === tx.transactionId)) return list;
            return [tx, ...list].slice(0, 200);
          });
        });
        this.txTimestamps.push(Date.now());
      });

      this.rxStomp.watch('/topic/fraud-alerts').subscribe(message => {
        const alert: FraudAlertEvent = JSON.parse(message.body);
        this.zone.run(() => {
          this.fraudAlerts.update(list => {
            if (list.some(a => a.alertId === alert.alertId)) return list;
            return [alert, ...list].slice(0, 200);
          });
        });
      });

    } catch (err) {
      console.warn('WebSocket initialization failed:', err);
    }
  }

  private startThroughputTracker(): void {
    setInterval(() => {
      const now = Date.now();
      this.txTimestamps = this.txTimestamps.filter(t => t > now - 1000);
      this.txPerSecond.set(this.txTimestamps.length);
    }, 1000);
  }

  disconnect(): void {
    if (this.pollingInterval) clearInterval(this.pollingInterval);
    this.rxStomp?.deactivate();
    this.connected.set(false);
  }
}
