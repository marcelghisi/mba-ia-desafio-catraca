import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { components } from '../../api/events.api';
import { RestrictedComponent } from '../../core/restricted.component';
import { EventFormComponent, TypedEvent } from './event-form.component';

type Event = components['schemas']['Event'];

@Component({
  selector: 'app-create-event-page',
  imports: [EventFormComponent, RestrictedComponent],
  template: `
    @if (restricted()) {
      <app-restricted area="organizadores" />
    } @else {
      <div class="form-panel">
        <h1>Criar evento</h1>
        <app-event-form action="Criar evento" [send]="create" />
      </div>
    }
  `,
})
export class CreateEventPage {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  protected readonly restricted = signal(false);

  protected readonly create = async (typed: TypedEvent): Promise<null> => {
    try {
      const event = await firstValueFrom(
        this.http.post<Event>('/api/internal/organizer/events', typed),
      );
      await this.router.navigate(['/organizer/events', event.id]);
    } catch (failure) {
      const status = failure instanceof HttpErrorResponse ? failure.status : 0;
      if (status === 403) this.restricted.set(true);
      else if (status !== 401) throw failure;
    }
    return null;
  };
}
