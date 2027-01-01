import { Routes } from '@angular/router';
import { organizerGuard } from './core/organizer.guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'Catraca',
    loadComponent: () => import('./features/home/home.page').then((m) => m.HomePage),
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
    title: 'Área de organizador | Catraca',
    loadComponent: () => import('./features/organizer/organizer.page').then((m) => m.OrganizerPage),
  },
  {
    path: 'organizer',
    title: 'Acesso restrito | Catraca',
    loadComponent: () =>
      import('./features/organizer/restricted.component').then((m) => m.RestrictedComponent),
  },
  {
    path: '**',
    title: 'Página não encontrada | Catraca',
    loadComponent: () => import('./features/not-found/not-found.page').then((m) => m.NotFoundPage),
  },
];
