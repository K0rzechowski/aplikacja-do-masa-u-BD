package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.roleToDb;
import static emino.backend.store.nosql.NoSqlValues.toDate;

import java.util.List;
import java.util.Objects;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Admin;
import emino.backend.models.Employee;
import emino.backend.models.MassageForCompany;
import emino.backend.models.User;
import emino.backend.models.UserRole;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Zapis użytkowników do kolekcji users. Wspólne dane leżą w dokumencie, a dane zależne od roli
 * w poddokumencie admin {companyId} albo employee {companyId, branchOfficeId, phoneNumber,
 * handledOfferIds} – uprawnienia pracownika to tablica identyfikatorów ofert.
 */
@Component
public class NoSqlUserWriter extends NoSqlStoreSupport {

    public NoSqlUserWriter(MongoTemplate mongo) {
        super(mongo);
    }

    @Transactional
    public <S extends User> S save(S user) {
        ObjectId id = user.getId() == null ? null : existingOid(Kind.USER, user.getId());
        boolean isNew = id == null;
        if (isNew) {
            id = user.getId() == null ? nextId(Kind.USER) : oid(Kind.USER, user.getId());
        }

        UserRole role = user instanceof Admin ? UserRole.ADMIN
                : user instanceof Employee ? UserRole.EMPLOYEE
                : user.getRole() == null ? UserRole.USER : user.getRole();

        Update update = new Update()
                .set("email", user.getEmail())
                .set("passwordHash", user.getPassword())
                .set("name", user.getName())
                .set("surname", user.getSurname())
                .set("dateOfBirth", toDate(user.getDateOfBirth()))
                .set("role", roleToDb(role));

        if (user instanceof Admin admin) {
            update.set("admin", new Document("companyId", oid(Kind.COMPANY, admin.getCompany().getId())))
                    .unset("employee");
        } else if (user instanceof Employee employee) {
            if (employee.getBranchOffice() == null) {
                throw new IllegalStateException("Pracownik nie jest przypisany do istniejącej placówki");
            }
            ObjectId branchId = oid(Kind.BRANCH_OFFICE, employee.getBranchOffice().getId());
            ObjectId companyId = employee.getCompany() != null
                    ? oid(Kind.COMPANY, employee.getCompany().getId())
                    : companyOfBranch(branchId);
            update.set("employee.companyId", companyId)
                    .set("employee.branchOfficeId", branchId)
                    .set("employee.phoneNumber", employee.getPhoneNumber())
                    .unset("admin");
            if (employee.getMassagesToHandle() != null) {
                List<ObjectId> handled = employee.getMassagesToHandle().stream()
                        .map(MassageForCompany::getId).filter(Objects::nonNull).distinct().sorted()
                        .map(offerId -> oid(Kind.OFFER, offerId))
                        .toList();
                update.set("employee.handledOfferIds", handled);
            } else if (isNew) {
                update.set("employee.handledOfferIds", List.of());
            }
        } else {
            update.unset("admin").unset("employee");
        }

        mongo.upsert(byId(id), update, Kind.USER.collection());
        user.setId(MongoIds.toLong(id));
        user.setRole(role);

        if (!isNew && role == UserRole.EMPLOYEE) {
            // Imię i nazwisko pracownika są skopiowane do jego zmian (shifts.employeeName)
            updateMulti(Kind.SHIFT, query(Criteria.where("employeeId").is(id)),
                    new Update().set("employeeName", user.getName() + " " + user.getSurname()));
        }
        return user;
    }

    @Transactional
    public void deleteById(Long id) {
        ObjectId userId = oid(Kind.USER, id);
        if (userId == null) {
            return;
        }
        detachEmployee(userId);
        remove(Kind.USER, byId(userId));
    }

    /**
     * Odpowiednik ON DELETE SET NULL: zmiany i rezerwacje usuwanego pracownika zostają, ale
     * tracą skopiowane odniesienie do niego (employeeId, employeeName).
     */
    void detachEmployee(ObjectId employeeId) {
        updateMulti(Kind.SHIFT, query(Criteria.where("employeeId").is(employeeId)),
                new Update().set("employeeId", null).set("employeeName", null));
        updateMulti(Kind.RESERVATION, query(Criteria.where("employeeId").is(employeeId)),
                new Update().set("employeeId", null));
    }

    private ObjectId companyOfBranch(ObjectId branchId) {
        Document owner = findOne(Kind.COMPANY, query(Criteria.where(NoSqlBranchOfficeStore.BRANCH_ID).is(branchId)));
        return owner == null ? null : owner.getObjectId(ID);
    }
}
