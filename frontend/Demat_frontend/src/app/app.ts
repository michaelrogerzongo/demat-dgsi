import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { FiltreListesComponent } from './shared/filtre-listes.component';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, FiltreListesComponent],
  template: '<router-outlet /><app-filtre-listes />'
})
export class App {}
