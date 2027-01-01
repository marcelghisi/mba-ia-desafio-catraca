import { Route, Routes } from '@angular/router';
import { organizerGuard } from './core/organizer.guard';

const notFound: Route = {
  path: '**',
  title: 'Página não encontrada | Catraca',
  loadComponent: () => import('./features/not-found/not-found.page').then((m) => m.NotFoundPage),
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
        loadComponent: () =>
          import('./features/organizer/restricted.component').then((m) => m.RestrictedComponent),
      },
    ],
  },
  notFound,
];
