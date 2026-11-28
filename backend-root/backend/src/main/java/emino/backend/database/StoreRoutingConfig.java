package emino.backend.database;

import static emino.backend.database.DatabaseType.NOSQL;
import static emino.backend.database.DatabaseType.OBJECT_RELATIONAL;
import static emino.backend.database.DatabaseType.RELATIONAL;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import emino.backend.repositories.*;
import emino.backend.store.*;
import emino.backend.store.nosql.*;
import emino.backend.store.objectrelational.*;

/**
 * Serwisy wstrzykują interfejsy *Store – tu powstają ich główne (@Primary) implementacje,
 * które kierują każde wywołanie do bazy wybranej dla bieżącego żądania.
 * <ul>
 *   <li>RELATIONAL – repozytoria Spring Data JPA,</li>
 *   <li>OBJECT_RELATIONAL – implementacje JDBC z pakietu store.objectrelational,</li>
 *   <li>NOSQL – implementacje MongoDB (MongoTemplate) z pakietu store.nosql.</li>
 * </ul>
 */
@Configuration
public class StoreRoutingConfig {

    @Bean
    @Primary
    public CompanyStore companyStore(CompanyRepository relational, OrCompanyStore objectRelational,
            NoSqlCompanyStore noSql) {
        return StoreRouter.of(CompanyStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public BranchOfficeStore branchOfficeStore(BranchOfficeRepository relational, OrBranchOfficeStore objectRelational,
            NoSqlBranchOfficeStore noSql) {
        return StoreRouter.of(BranchOfficeStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public CompanyOpenTimeStore companyOpenTimeStore(CompanyOpenTimeRepository relational, OrCompanyOpenTimeStore objectRelational,
            NoSqlCompanyOpenTimeStore noSql) {
        return StoreRouter.of(CompanyOpenTimeStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public RoomStore roomStore(RoomRepository relational, OrRoomStore objectRelational,
            NoSqlRoomStore noSql) {
        return StoreRouter.of(RoomStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public UserStore userStore(UserRepository relational, OrUserStore objectRelational,
            NoSqlUserStore noSql) {
        return StoreRouter.of(UserStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public AdminStore adminStore(AdminRepository relational, OrAdminStore objectRelational,
            NoSqlAdminStore noSql) {
        return StoreRouter.of(AdminStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public EmployeeStore employeeStore(EmployeeRepository relational, OrEmployeeStore objectRelational,
            NoSqlEmployeeStore noSql) {
        return StoreRouter.of(EmployeeStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public MassageStore massageStore(MassageRepository relational, OrMassageStore objectRelational,
            NoSqlMassageStore noSql) {
        return StoreRouter.of(MassageStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public MassageForCompanyStore massageForCompanyStore(MassageForCompanyRepository relational, OrMassageForCompanyStore objectRelational,
            NoSqlMassageForCompanyStore noSql) {
        return StoreRouter.of(MassageForCompanyStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public MassageForSymptomStore massageForSymptomStore(MassageForSymptomRepository relational, OrMassageForSymptomStore objectRelational,
            NoSqlMassageForSymptomStore noSql) {
        return StoreRouter.of(MassageForSymptomStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public SymptomStore symptomStore(SymptomRepository relational, OrSymptomStore objectRelational,
            NoSqlSymptomStore noSql) {
        return StoreRouter.of(SymptomStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public ShiftStore shiftStore(ShiftRepository relational, OrShiftStore objectRelational,
            NoSqlShiftStore noSql) {
        return StoreRouter.of(ShiftStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public ReservationStore reservationStore(ReservationRepository relational, OrReservationStore objectRelational,
            NoSqlReservationStore noSql) {
        return StoreRouter.of(ReservationStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public NoteFromVisitStore noteFromVisitStore(NoteFromVisitRepository relational, OrNoteFromVisitStore objectRelational,
            NoSqlNoteFromVisitStore noSql) {
        return StoreRouter.of(NoteFromVisitStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }

    @Bean
    @Primary
    public ReviewStore reviewStore(ReviewRepository relational, OrReviewStore objectRelational,
            NoSqlReviewStore noSql) {
        return StoreRouter.of(ReviewStore.class).on(RELATIONAL, relational).on(OBJECT_RELATIONAL, objectRelational)
                .on(NOSQL, noSql).build();
    }
}
