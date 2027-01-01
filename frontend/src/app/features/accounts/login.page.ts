import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { UNEXPECTED_ERROR } from '../../core/messages';
import { SessionService } from '../../core/session.service';

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <form class="form-panel" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <h1>Entrar</h1>
      @if (registered && !error()) {
        <p class="notice notice-success" role="status">Conta criada. Entre com seu e-mail e senha.</p>
      }
      @if (error()) {
        <p class="notice notice-danger" role="alert">{{ error() }}</p>
      }
      <div class="field">
        <label for="email">E-mail</label>
        <input id="email" type="email" autocomplete="email" formControlName="email" />
      </div>
      <div class="field">
        <label for="password">Senha</label>
        <input
          id="password"
          type="password"
          autocomplete="current-password"
          formControlName="password"
        />
      </div>
      <button class="button" type="submit" [disabled]="sending()">Entrar</button>
      <p class="small">Não tem conta? <a routerLink="/register">Criar conta</a></p>
    </form>
  `,
})
export class LoginPage {
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly registered =
    this.router.currentNavigation()?.extras.state?.['registered'] === true;
  protected readonly form = inject(NonNullableFormBuilder).group({ email: '', password: '' });
  protected readonly sending = signal(false);
  protected readonly error = signal('');

  protected async submit(): Promise<void> {
    if (this.sending()) return;
    this.sending.set(true);
    this.error.set('');
    try {
      const { email, password } = this.form.getRawValue();
      const user = await this.session.login(email, password);
      const home = user.role === 'ORGANIZER' ? '/organizer' : '/';
      await this.router.navigateByUrl(this.returnUrl() ?? home);
    } catch (failure) {
      const refused = failure instanceof HttpErrorResponse && failure.status === 401;
      this.error.set(refused ? 'E-mail ou senha incorretos.' : UNEXPECTED_ERROR);
    } finally {
      this.sending.set(false);
    }
  }

  /** Only a path of this site is accepted: `//host` and `/\host` are addresses of other sites. */
  private returnUrl(): string | null {
    const asked = this.route.snapshot.queryParamMap.get('returnUrl');
    return asked && /^\/(?![/\\])/.test(asked) ? asked : null;
  }
}
