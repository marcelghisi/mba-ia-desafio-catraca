import { inject } from '@angular/core';
import { CanMatchFn, Router } from '@angular/router';
import { SessionService } from './session.service';

/**
 * A visitor goes to the login. For a participant the route does not match, and the next one for the same path
 * shows the restricted access notice. The server checks the role again in every request.
 */
export const organizerGuard: CanMatchFn = () => {
  const router = inject(Router);
  const user = inject(SessionService).user();

  if (!user) {
    const returnUrl = router.currentNavigation()?.extractedUrl.toString();
    return router.createUrlTree(['/login'], { queryParams: { returnUrl } });
  }
  return user.role === 'ORGANIZER';
};
