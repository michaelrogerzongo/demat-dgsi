import { inject } from '@angular/core';
import { Router, Routes, CanActivateFn } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from './core/services/auth.service';
import { ProfilService } from './core/services/profil.service';
import { createAuthGuard, AuthGuardData } from 'keycloak-angular';

const authGuard: CanActivateFn = createAuthGuard<CanActivateFn>(
  async (_, state, data: AuthGuardData) => {
    if (data.authenticated) return true;
    // Après la connexion, la personne revient sur l'écran demandé.
    await data.keycloak.login({ redirectUri: window.location.origin + state.url });
    return false;
  }
);

const roleGuard = (...roles: string[]): CanActivateFn =>
  createAuthGuard<CanActivateFn>(async (_, __, data: AuthGuardData) =>
    roles.some(r => data.grantedRoles.realmRoles.includes(r))
  );

/** Écrans d'administration : super administrateur, ou l'un des profils donnés. Le serveur revérifie tout. */
const profilGuard = (...codes: string[]): CanActivateFn => () => {
  const profil = inject(ProfilService);
  const auth = inject(AuthService);
  const router = inject(Router);
  return profil.charger().pipe(map(() =>
    auth.isSuperAdmin() || profil.aProfil(...codes) || router.parseUrl('/dashboard')));
};

export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./accueil/public-layout.component').then(m => m.PublicLayoutComponent),
    children: [
      { path: '', pathMatch: 'full', loadComponent: () => import('./accueil/accueil.component').then(m => m.AccueilComponent) },
      { path: 'demarches/:code', data: { public: true }, loadComponent: () => import('./catalogue/procedure-detail.component').then(m => m.ProcedureDetailComponent) },
      { path: 'suivi', loadComponent: () => import('./suivi/suivi-public.component').then(m => m.SuiviPublicComponent) },
      { path: 'suivi/:reference', loadComponent: () => import('./suivi/suivi-public.component').then(m => m.SuiviPublicComponent) }
    ]
  },
  {
    path: '',
    loadComponent: () => import('./layout/layout.component').then(m => m.LayoutComponent),
    canActivate: [authGuard],
    children: [
      { path: 'dashboard', loadComponent: () => import('./dashboard/dashboard.component').then(m => m.DashboardComponent) },
      { path: 'catalogue', loadComponent: () => import('./catalogue/catalogue.component').then(m => m.CatalogueComponent) },
      { path: 'catalogue/:code', loadComponent: () => import('./catalogue/procedure-detail.component').then(m => m.ProcedureDetailComponent) },
      { path: 'notifications', loadComponent: () => import('./notifications/mes-notifications.component').then(m => m.MesNotificationsComponent) },
      { path: 'dossiers', loadComponent: () => import('./dossiers/dossiers.component').then(m => m.DossiersComponent) },
      { path: 'dossiers/nouveau', loadComponent: () => import('./dossiers/dossier-form.component').then(m => m.DossierFormComponent) },
      { path: 'dossiers/:reference', loadComponent: () => import('./dossiers/dossier-detail.component').then(m => m.DossierDetailComponent) },
      { path: 'agent/queue', canActivate: [roleGuard('ROLE_AGENT', 'ROLE_ADMIN', 'ROLE_SUPER_ADMIN')], loadComponent: () => import('./dossiers/queue.component').then(m => m.QueueComponent) },
      { path: 'agent/dossier/:reference', canActivate: [roleGuard('ROLE_AGENT', 'ROLE_ADMIN', 'ROLE_SUPER_ADMIN')], loadComponent: () => import('./dossiers/dossier-detail.component').then(m => m.DossierDetailComponent) },
      { path: 'admin/utilisateurs', canActivate: [profilGuard('ADMIN_ORGANISATION')], loadComponent: () => import('./admin/utilisateurs-admin.component').then(m => m.UtilisateursAdminComponent) },
      { path: 'admin/utilisateurs/:id', canActivate: [profilGuard('ADMIN_ORGANISATION')], loadComponent: () => import('./admin/utilisateur-detail.component').then(m => m.UtilisateurDetailComponent) },
      { path: 'admin/organisations', canActivate: [roleGuard('ROLE_SUPER_ADMIN')], loadComponent: () => import('./admin/organisations-admin.component').then(m => m.OrganisationsAdminComponent) },
      { path: 'admin/organisations/nouvelle', canActivate: [roleGuard('ROLE_SUPER_ADMIN')], loadComponent: () => import('./admin/organisation-form.component').then(m => m.OrganisationFormComponent) },
      { path: 'admin/organisations/:id/modifier', canActivate: [roleGuard('ROLE_SUPER_ADMIN')], loadComponent: () => import('./admin/organisation-form.component').then(m => m.OrganisationFormComponent) },
      { path: 'admin/procedures', canActivate: [profilGuard('ADMIN_ORGANISATION', 'RESPONSABLE_PROCEDURE')], loadComponent: () => import('./admin/procedures-admin.component').then(m => m.ProceduresAdminComponent) },
      { path: 'admin/procedures/nouvelle', canActivate: [profilGuard('ADMIN_ORGANISATION')], loadComponent: () => import('./admin/procedure-form.component').then(m => m.ProcedureFormComponent) },
      { path: 'admin/procedures/:code/versions', canActivate: [profilGuard('ADMIN_ORGANISATION', 'RESPONSABLE_PROCEDURE')], loadComponent: () => import('./admin/versions-admin.component').then(m => m.VersionsAdminComponent) },
      { path: 'admin/procedures/:code/versions/:numero/editeur', canActivate: [profilGuard('ADMIN_ORGANISATION', 'RESPONSABLE_PROCEDURE')], loadComponent: () => import('./admin/editeur/editeur.component').then(m => m.EditeurComponent) },
      { path: 'admin/atelier-modeles', canActivate: [profilGuard('ADMIN_ORGANISATION', 'RESPONSABLE_PROCEDURE')], loadComponent: () => import('./admin/atelier/atelier-modeles.component').then(m => m.AtelierModelesComponent) },
      { path: 'admin/modeles-document', canActivate: [profilGuard('ADMIN_ORGANISATION', 'RESPONSABLE_PROCEDURE')], loadComponent: () => import('./admin/modeles-document.component').then(m => m.ModelesDocumentComponent) },
      { path: 'admin/referentiels/types-operations', canActivate: [roleGuard('ROLE_SUPER_ADMIN')], loadComponent: () => import('./admin/referentiels/types-operations-admin.component').then(m => m.TypesOperationsAdminComponent) },
      { path: 'admin/referentiels/types-documents', canActivate: [roleGuard('ROLE_SUPER_ADMIN')], loadComponent: () => import('./admin/referentiels/types-documents-admin.component').then(m => m.TypesDocumentsAdminComponent) },
      { path: 'admin/referentiels/regles-escalade', canActivate: [roleGuard('ROLE_SUPER_ADMIN')], loadComponent: () => import('./admin/referentiels/regles-escalade-admin.component').then(m => m.ReglesEscaladeAdminComponent) },
      { path: 'admin/procedures/:code/modifier', canActivate: [profilGuard('ADMIN_ORGANISATION')], loadComponent: () => import('./admin/procedure-form.component').then(m => m.ProcedureFormComponent) },
      { path: 'admin/notifications', canActivate: [roleGuard('ROLE_SUPER_ADMIN')], loadComponent: () => import('./admin/notifications-admin.component').then(m => m.NotificationsAdminComponent) },
      { path: '**', redirectTo: 'dashboard' }
    ]
  },
  { path: '**', redirectTo: 'dashboard' }
];
