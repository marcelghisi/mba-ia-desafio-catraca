import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { components } from '../../api/accounts.api';
import { UNEXPECTED_ERROR } from '../../core/messages';
import { RestrictedComponent } from './restricted.component';

type OrganizerProfile = components['schemas']['OrganizerProfile'];

@Component({
  selector: 'app-organizer-page',
  imports: [RestrictedComponent],
  template: `
    @if (profile(); as profile) {
      <h1>Área de organizador</h1>
      <p>Olá, {{ profile.name }}.</p>
    } @else if (restricted()) {
      <app-restricted />
    } @else if (error()) {
      <p class="notice notice-danger" role="alert">{{ error() }}</p>
    }
  `,
})
export class OrganizerPage {
  protected readonly profile = signal<OrganizerProfile | null>(null);
  protected readonly restricted = signal(false);
  protected readonly error = signal('');

  constructor() {
    inject(HttpClient)
      .get<OrganizerProfile>('/api/internal/organizer/profile')
      .subscribe({
        next: (profile) => this.profile.set(profile),
        error: (failure: HttpErrorResponse) => {
          if (failure.status === 403) {
            this.restricted.set(true);
          } else if (failure.status !== 401) {
            this.error.set(UNEXPECTED_ERROR);
          }
        },
      });
  }
}
