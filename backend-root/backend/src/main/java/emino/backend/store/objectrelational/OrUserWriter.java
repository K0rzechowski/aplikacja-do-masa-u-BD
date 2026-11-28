package emino.backend.store.objectrelational;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Admin;
import emino.backend.models.Employee;
import emino.backend.models.MassageForCompany;
import emino.backend.models.User;

/**
 * Zapis użytkowników do hierarchii dziedziczenia users -> client / employee / admin.
 * Tabelę docelową wyznacza klasa obiektu (rola w bazie wynika z tabeli, nie z kolumny).
 */
@Component
public class OrUserWriter extends OrStoreSupport {

    public OrUserWriter(NamedParameterJdbcTemplate objectRelationalJdbc) {
        super(objectRelationalJdbc);
    }

    @Transactional
    public <S extends User> S save(S user) {
        if (user instanceof Admin admin) {
            saveAdmin(admin);
        } else if (user instanceof Employee employee) {
            saveEmployee(employee);
        } else {
            saveClient(user);
        }
        return user;
    }

    public void deleteById(Long id) {
        // DELETE na tabeli nadrzędnej usuwa wiersz z dowolnej tabeli potomnej
        update("DELETE FROM users WHERE id = :id", id(id));
    }

    private void saveClient(User user) {
        MapSqlParameterSource params = commonParams(user);
        if (existsIn("client", user.getId())) {
            update(updateSql("client", ""), params);
        } else {
            user.setId(insertReturningId(insertSql("client", "", ""), params));
        }
    }

    private void saveAdmin(Admin admin) {
        MapSqlParameterSource params = commonParams(admin)
                .addValue("companyId", admin.getCompany().getId());
        if (existsIn("admin", admin.getId())) {
            update(updateSql("admin", ", company_id = :companyId"), params);
        } else {
            admin.setId(insertReturningId(insertSql("admin", ", company_id", ", :companyId"), params));
        }
    }

    private void saveEmployee(Employee employee) {
        MapSqlParameterSource params = commonParams(employee)
                .addValue("branchOfficeId", employee.getBranchOffice().getId())
                .addValue("phoneNumber", employee.getPhoneNumber());
        if (existsIn("employee", employee.getId())) {
            update(updateSql("employee", ", branch_office_id = :branchOfficeId, phone_number = :phoneNumber"), params);
        } else {
            employee.setId(insertReturningId(
                    insertSql("employee", ", branch_office_id, phone_number", ", :branchOfficeId, :phoneNumber"), params));
        }
        if (employee.getMassagesToHandle() != null) {
            syncHandledMassages(employee.getId(), employee.getMassagesToHandle());
        }
    }

    /**
     * Synchronizuje uprawnienia przez różnicę zbiorów (a nie "usuń wszystko i wstaw"),
     * żeby nie zerować employee_id w historycznych rezerwacjach dla zachowanych uprawnień.
     */
    private void syncHandledMassages(Long employeeId, Set<MassageForCompany> massages) {
        Set<Long> wanted = massages.stream().map(MassageForCompany::getId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        List<Long> current = jdbc.queryForList(
                "SELECT massage_for_company_id FROM handled_massage WHERE employee_id = :id", id(employeeId), Long.class);

        for (Long massageId : current) {
            if (!wanted.contains(massageId)) {
                update("DELETE FROM handled_massage WHERE employee_id = :employeeId AND massage_for_company_id = :massageId",
                        Map.of("employeeId", employeeId, "massageId", massageId));
            }
        }
        for (Long massageId : wanted) {
            if (!current.contains(massageId)) {
                update("INSERT INTO handled_massage (employee_id, massage_for_company_id) VALUES (:employeeId, :massageId)",
                        Map.of("employeeId", employeeId, "massageId", massageId));
            }
        }
    }

    private boolean existsIn(String table, Long id) {
        return id != null && exists("SELECT 1 FROM " + table + " WHERE id = :id", id(id));
    }

    private static MapSqlParameterSource commonParams(User user) {
        return new MapSqlParameterSource()
                .addValue("id", user.getId())
                .addValue("email", user.getEmail())
                .addValue("password", user.getPassword())
                .addValue("name", user.getName())
                .addValue("surname", user.getSurname())
                .addValue("dateOfBirth", user.getDateOfBirth());
    }

    private static String insertSql(String table, String extraColumns, String extraValues) {
        return "INSERT INTO " + table + " (id, email, password_hash, name, surname, date_of_birth" + extraColumns + ")"
                + " VALUES (coalesce(CAST(:id AS bigint), nextval('users_id_seq')), CAST(:email AS citext), :password,"
                + " :name, :surname, :dateOfBirth" + extraValues + ")"
                + " RETURNING id";
    }

    private static String updateSql(String table, String extraAssignments) {
        return "UPDATE " + table + " SET email = CAST(:email AS citext), password_hash = :password, name = :name,"
                + " surname = :surname, date_of_birth = :dateOfBirth" + extraAssignments + " WHERE id = :id";
    }
}
