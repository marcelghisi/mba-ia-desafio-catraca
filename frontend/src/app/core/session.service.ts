import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { components } from '../api/accounts.api';

export type Account = components['schemas']['Account'];
type Session = components['schemas']['Session'];

const SESSION_URL = '/api/internal/session';

/** Who is logged in, as last told by the server. It only decides what to show; access is checked by the server. */
@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly http = inject(HttpClient);
  private readonly current = signal<Account | null>(null);

  readonly user = this.current.asReadonly();

  async load(): Promise<void> {
    const session = await firstValueFrom(this.http.get<Session>(SESSION_URL));
    this.current.set(session.user ?? null);
  }

  async login(email: string, password: string): Promise<Account> {
    const form = new HttpParams().set('email', email).set('password', password);
    const session = await firstValueFrom(this.http.post<Session>(SESSION_URL, form));
    this.current.set(session.user!);
    return session.user!;
  }

  async logout(): Promise<void> {
    await firstValueFrom(this.http.delete(SESSION_URL));
    this.clear();
  }

  /** Forgets the person without asking the server, for when it has already ended the session. */
  clear(): void {
    this.current.set(null);
  }
}
