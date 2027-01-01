import { Component, input } from '@angular/core';

/** Used inside a page or as the page itself; then `area` comes from the data of the route. */
@Component({
  selector: 'app-restricted',
  template: '<p class="notice notice-danger" role="alert">Acesso restrito a {{ area() }}.</p>',
})
export class RestrictedComponent {
  readonly area = input.required<'organizadores' | 'participantes'>();
}
