import { HttpEvent, HttpHandler, HttpHeaders, HttpInterceptor, HttpRequest } from "@angular/common/http";
import { Injectable } from "@angular/core";
import { Observable } from "rxjs/internal/Observable";
import { DATABASE_HEADER, DatabaseService } from "../services/database.service";

@Injectable()
export class CredentialsInterceptor implements HttpInterceptor {
  intercept(
    req: HttpRequest<any>,
    next: HttpHandler
  ): Observable<HttpEvent<any>> {
    const database = DatabaseService.selected();
    const databaseHeaders: Record<string, string> = database ? { [DATABASE_HEADER]: database } : {};

    if (req.body instanceof FormData) {
      const clonedReq = req.clone({
        setHeaders: databaseHeaders,
        withCredentials: true,
      })
      return next.handle(clonedReq);
    }

    const clonedReq = req.clone({
      headers: new HttpHeaders({'Content-Type': 'application/json', ...databaseHeaders}),
      withCredentials: true,
    });
    return next.handle(clonedReq);
  }
}