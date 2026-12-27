import { Injectable, inject } from '@angular/core';
import Keycloak from 'keycloak-js';

export interface AuthUser {
  id: string;
  nom: string;
  username: string;
  firstName: string;
  email: string;
  roles: string[];
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private kc = inject(Keycloak);

  user(): AuthUser | null {
    // tokenParsed est disponible des que le JWT est valide (apres login).
    // kc.profile, lui, n'est peuple que si initOptions.loadUserProfile=true :
    // en keycloak-js 26, le defaut est false (change depuis les versions precedentes).
    // Sans ce fallback, user() retournait null -> dossier-form.confirmer() echouait
    // (TypeError silencieux sur user()!.id, ou message "Session indisponible" avec le guard).
    const tp = this.kc.tokenParsed as Record<string, any> | undefined;
    if (!tp) return null;
    const p = this.kc.profile;
    const username = p?.username ?? tp?.['preferred_username'] ?? p?.email ?? tp?.['email'] ?? '';
    return {
      id: p?.id ?? tp?.['sub'] ?? '',
      nom: username,
      username,
      firstName: p?.firstName ?? tp?.['given_name'] ?? username,
      email: p?.email ?? tp?.['email'] ?? '',
      roles: this.kc.realmAccess?.roles ?? []
    };
  }

  isAgent(): boolean {
    return this.hasRole('ROLE_AGENT', 'ROLE_ADMIN', 'ROLE_SUPER_ADMIN');
  }

  isAdmin(): boolean {
    return this.hasRole('ROLE_ADMIN', 'ROLE_SUPER_ADMIN');
  }

  isSuperAdmin(): boolean {
    return this.hasRole('ROLE_SUPER_ADMIN');
  }

  hasRole(...roles: string[]): boolean {
    const r = this.kc.realmAccess?.roles ?? [];
    return roles.some(x => r.includes(x));
  }

  initials(): string {
    const n = this.user()?.nom ?? '';
    return n.slice(0, 2).toUpperCase() || '?';
  }

  displayName(): string {
    return this.user()?.nom ?? 'Utilisateur';
  }

  roleLabel(): string {
    if (this.isSuperAdmin()) return 'Super administrateur';
    if (this.isAgent()) return 'Agent';
    return 'Citoyen';
  }

  connecte(): boolean {
    return !!this.kc.authenticated;
  }

  login(retour = '/dashboard'): void {
    this.kc.login({ redirectUri: window.location.origin + retour });
  }

  logout(): void {
    this.kc.logout({ redirectUri: window.location.origin });
  }
}
