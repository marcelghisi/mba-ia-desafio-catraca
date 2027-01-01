import { Route, Routes } from '@angular/router';
import { organizerGuard } from './core/organizer.guard';
import { participantGuard } from './core/participant.guard';

const notFound: Route = {
  path: '**',
  title: 'Página não encontrada | Catraca',
  loadComponent: () => import('./features/not-found/not-found.page').then((m) => m.NotFoundPage),
};

const participantsOnly: Omit<Route, 'path'> = {
  title: 'Acesso restrito | Catraca',
  data: { area: 'participantes' },
  loadComponent: () => import('./core/restricted.component').then((m) => m.RestrictedComponent),
};

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'Catraca',
    loadComponent: () => import('./features/showcase/showcase.page').then((m) => m.ShowcasePage),
  },
  {
    path: 'login',
    title: 'Entrar | Catraca',
    loadComponent: () => import('./features/accounts/login.page').then((m) => m.LoginPage),
  },
  {
    path: 'register',
    title: 'Criar conta | Catraca',
    loadComponent: () => import('./features/accounts/register.page').then((m) => m.RegisterPage),
  },
  {
    path: 'events/:id/purchase',
    canMatch: [participantGuard],
    title: 'Comprar ingresso | Catraca',
    loadComponent: () => import('./features/tickets/purchase.page').then((m) => m.PurchasePage),
  },
  { path: 'events/:id/purchase', ...participantsOnly },
  {
    path: 'tickets',
    canMatch: [participantGuard],
    title: 'Meus ingressos | Catraca',
    loadComponent: () => import('./features/tickets/my-tickets.page').then((m) => m.MyTicketsPage),
  },
  { path: 'tickets', ...participantsOnly },
  {
    path: 'organizer',
    canMatch: [organizerGuard],
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Área de organizador | Catraca',
        loadComponent: () =>
          import('./features/organizer/organizer.page').then((m) => m.OrganizerPage),
      },
      {
        path: 'events/new',
        title: 'Criar evento | Catraca',
        loadComponent: () =>
          import('./features/organizer/create-event.page').then((m) => m.CreateEventPage),
      },
      {
        path: 'events/:id',
        title: 'Gerenciar evento | Catraca',
        loadComponent: () =>
          import('./features/organizer/manage-event.page').then((m) => m.ManageEventPage),
      },
      notFound,
    ],
  },
  {
    path: 'organizer',
    children: [
      {
        path: '**',
        title: 'Acesso restrito | Catraca',
        data: { area: 'organizadores' },
        loadComponent: () =>
          import('./core/restricted.component').then((m) => m.RestrictedComponent),
      },
    ],
  },
  notFound,
];
