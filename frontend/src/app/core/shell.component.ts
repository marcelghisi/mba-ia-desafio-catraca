import { Component, inject, signal } from '@angular/core';
import { Router, RouterLink, RouterOutlet } from '@angular/router';
import { UNEXPECTED_ERROR } from './messages';
import { SessionService } from './session.service';

@Component({
  selector: 'app-shell',
  imports: [RouterLink, RouterOutlet],
  template: `
    <header class="topbar">
      <a class="brand" routerLink="/">Catraca</a>
      @if (user(); as user) {
        @if (user.role === 'ORGANIZER') {
          <a routerLink="/organizer">Meus eventos</a>
        } @else {
          <a routerLink="/tickets">Meus ingressos</a>
        }
        <span class="person">{{ user.name }}</span>
        <button class="button-secondary" type="button" (click)="logout()">Sair</button>
      } @else {
        <a routerLink="/login">Entrar</a>
        <a routerLink="/register">Criar conta</a>
      }
    </header>
    <main class="page">
      @if (error()) {
        <p class="notice notice-danger" role="alert">{{ error() }}</p>
      }
      <router-outlet />
    </main>
  `,
})
export class ShellComponent {
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);

  protected readonly user = this.session.user;
  protected readonly error = signal('');

  protected async logout(): Promise<void> {
    this.error.set('');
    try {
      await this.session.logout();
    } catch {
      this.error.set(UNEXPECTED_ERROR);
      return;
    }
    await this.router.navigateByUrl('/');
  }
}
