import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, Observable, catchError, map, of } from 'rxjs';
import { environment } from '../../environments/environment';
import { DatabaseInfo, DatabaseStatus, DatabaseType } from '../models/database';

const STORAGE_KEY = 'database';
export const DATABASE_HEADER = 'X-Database';

/**
 * Wybór bazy danych, z której korzysta backend.
 * Wybór jest zapisywany w localStorage i dołączany do każdego żądania (nagłówek X-Database).
 */
@Injectable({
  providedIn: 'root'
})
export class DatabaseService {

  private baseUrl = `${environment.baseUrl}/database`;

  private databasesSubject = new BehaviorSubject<DatabaseInfo[]>([]);
  public databases = this.databasesSubject.asObservable();

  /** Wybrana baza (stała do przeładowania strony – przełączenie przeładowuje aplikację). */
  public currentDatabase: Observable<DatabaseInfo | undefined> = this.databases.pipe(
    map(list => list.find(db => db.type === this.current))
  );

  constructor(private httpClient: HttpClient) {
    this.refresh();
  }

  /** Używane przez interceptor – bez wstrzykiwania HttpClient, żeby uniknąć cyklu zależności. */
  static selected(): DatabaseType | null {
    return localStorage.getItem(STORAGE_KEY) as DatabaseType | null;
  }

  get current(): DatabaseType {
    return DatabaseService.selected() ?? 'RELATIONAL';
  }

  refresh(): void {
    this.httpClient.get<DatabaseStatus>(this.baseUrl).pipe(
      catchError(() => of(null))
    ).subscribe(status => {
      if (!status) {
        return;
      }
      if (!DatabaseService.selected()) {
        localStorage.setItem(STORAGE_KEY, status.defaultType);
      }
      this.databasesSubject.next(status.databases);
    });
  }

  /**
   * Przełącza na następną dostępną bazę i przeładowuje aplikację, żeby pobrać dane od nowa.
   * Gdy wybrana baza jest niedostępna (np. po awarii), wybiera pierwszą dostępną.
   */
  switchToNext(): void {
    const available = this.databasesSubject.value.filter(db => db.available);
    const index = available.findIndex(db => db.type === this.current);
    if (available.length === 0 || (index !== -1 && available.length === 1)) {
      return;
    }
    const next = available[(index + 1) % available.length];
    localStorage.setItem(STORAGE_KEY, next.type);
    window.location.reload();
  }
}
