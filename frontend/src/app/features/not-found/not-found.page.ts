import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-not-found-page',
  imports: [RouterLink],
  template: `
    <h1>Página não encontrada</h1>
    <p>Este endereço não existe. <a routerLink="/">Ir para a página inicial</a></p>
  `,
})
export class NotFoundPage {}
