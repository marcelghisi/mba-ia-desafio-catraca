import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { components } from '../../api/accounts.api';
import { UNEXPECTED_ERROR } from '../../core/messages';

type Field = 'name' | 'email' | 'password';
type FieldError = components['schemas']['FieldError'];

const MESSAGES: Record<Field, Record<FieldError['code'], string>> = {
  name: {
    required: 'Informe o nome.',
    malformed: 'O nome tem caracteres que não podem ser usados.',
    too_long: 'Use até 200 caracteres.',
  },
  email: {
    required: 'Informe o e-mail.',
    malformed: 'Informe um e-mail válido, como nome@exemplo.com.',
    too_long: 'Use até 254 caracteres.',
  },
  password: {
    required: 'Informe a senha.',
    malformed: 'A senha tem caracteres que não podem ser usados.',
    too_long: 'Use uma senha mais curta.',
  },
};

/** The rules live in the server; the page only shows what it answers for each field. */
@Component({
  selector: 'app-register-page',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <form class="form-panel" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <h1>Criar conta</h1>
      @if (error()) {
        <p class="notice notice-danger" role="alert">{{ error() }}</p>
      }
      @for (field of fields; track field.id) {
        <div class="field">
          <label [for]="field.id">{{ field.label }}</label>
          <input
            [id]="field.id"
            [type]="field.type"
            [autocomplete]="field.autocomplete"
            [formControlName]="field.id"
            [attr.aria-invalid]="errors()[field.id] ? true : null"
            [attr.aria-describedby]="errors()[field.id] ? field.id + '-error' : null"
          />
          @if (errors()[field.id]; as message) {
            <p class="field-error" role="alert" [id]="field.id + '-error'">{{ message }}</p>
          }
        </div>
      }
      <button class="button" type="submit" [disabled]="sending()">Criar conta</button>
      <p class="small">Já tem conta? <a routerLink="/login">Entrar</a></p>
    </form>
  `,
})
export class RegisterPage {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  protected readonly fields: { id: Field; label: string; type: string; autocomplete: AutoFill }[] = [
    { id: 'name', label: 'Nome', type: 'text', autocomplete: 'name' },
    { id: 'email', label: 'E-mail', type: 'email', autocomplete: 'email' },
    { id: 'password', label: 'Senha', type: 'password', autocomplete: 'new-password' },
  ];
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: '',
    email: '',
    password: '',
  });
  protected readonly sending = signal(false);
  protected readonly error = signal('');
  protected readonly errors = signal<Partial<Record<Field, string>>>({});

  protected async submit(): Promise<void> {
    if (this.sending()) return;
    this.sending.set(true);
    this.error.set('');
    this.errors.set({});
    try {
      await firstValueFrom(this.http.post('/api/internal/accounts', this.form.getRawValue()));
      await this.router.navigateByUrl('/login', { state: { registered: true } });
    } catch (failure) {
      this.show(failure);
    } finally {
      this.sending.set(false);
    }
  }

  private show(failure: unknown): void {
    const body = failure instanceof HttpErrorResponse ? failure.error : null;
    if (body?.error === 'email_already_registered') {
      this.errors.set({ email: 'Este e-mail já tem uma conta.' });
    } else if (body?.error === 'invalid_request' && body.fields) {
      const invalid = body.fields as FieldError[];
      this.errors.set(
        Object.fromEntries(
          invalid.map(({ field, code }) => [field, MESSAGES[field as Field][code]]),
        ),
      );
    } else {
      this.error.set(UNEXPECTED_ERROR);
    }
  }
}
