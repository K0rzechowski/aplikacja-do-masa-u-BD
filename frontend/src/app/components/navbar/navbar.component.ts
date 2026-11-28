import { Component } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthenticationService } from '../../services/authentication.service';
import { User } from '../../models/auth/user';
import { Observable } from 'rxjs';
import { AuthenticationRequest } from '../../models/auth/authenticationRequest';
import { AsyncPipe } from '@angular/common';
import { CompanyService } from '../../services/company.service';
import { Company } from '../../models/company';
import { DatabaseService } from '../../services/database.service';
import { DatabaseInfo } from '../../models/database';

@Component({
  selector: 'app-navbar',
  imports: [RouterLink, AsyncPipe],
  templateUrl: './navbar.component.html',
  styleUrl: './navbar.component.css'
}) 
export class NavbarComponent {
  companies: Company[] = [];

  get isAuthenticated$(): Observable<boolean> {
    return this.authService.isAuthenticated;
  }

  get currentUser$(): Observable<User | null> {
    return this.authService.currentUser;
  }

  get currentCompany$(): Observable<Company | null> {
    return this.companyService.currentCompany;
  }

  get currentDatabase$(): Observable<DatabaseInfo | undefined> {
    return this.databaseService.currentDatabase;
  }

  constructor(
    private authService: AuthenticationService,
    private companyService: CompanyService,
    private databaseService: DatabaseService,
    private router: Router
  ) {
    this.companyService.getAll().subscribe((data: Company[]) => {
      this.companies = data;
    });
  }

  setCurrentCompany(company: Company) {
    this.companyService.setCurrentCompany(company);
    this.router.navigate([company.city, company.name, 'massages']);
  }

  switchDatabase() {
    this.databaseService.switchToNext();
  }
}
