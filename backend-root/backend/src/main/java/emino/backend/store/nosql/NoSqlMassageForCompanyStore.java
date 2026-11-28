package emino.backend.store.nosql;

import static emino.backend.store.nosql.NoSqlValues.toDecimal;

import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import emino.backend.models.Company;
import emino.backend.models.Massage;
import emino.backend.models.MassageForCompany;
import emino.backend.store.MassageForCompanyStore;
import emino.backend.store.nosql.MongoIds.Kind;

/**
 * Kolekcja offers – oferta firmy z kopią nazwy masażu (massageName), ceną Decimal128
 * i czasem trwania. Oferty są wyszukiwane niezależnie, więc mają własną kolekcję.
 */
@Component
public class NoSqlMassageForCompanyStore extends NoSqlStoreSupport implements MassageForCompanyStore {

    /** Czas trwania nowej oferty – aplikacja go nie edytuje (zmiany trwają godzinę). */
    private static final int DEFAULT_DURATION_MINUTES = 60;

    public NoSqlMassageForCompanyStore(MongoTemplate mongo) {
        super(mongo);
    }

    @Override
    @Transactional
    public <S extends MassageForCompany> S save(S offer) {
        ObjectId massageId = oid(Kind.MASSAGE, offer.getMassage().getId());
        Document massage = findOne(Kind.MASSAGE, byId(massageId));
        String massageName = massage != null ? massage.getString("name") : offer.getMassage().getName();

        Update update = new Update()
                .set("companyId", oid(Kind.COMPANY, offer.getCompany().getId()))
                .set("massageId", massageId)
                .set("massageName", massageName)
                .set("price", toDecimal(offer.getPrice()))
                .set("imageUrl", offer.getImageUrl())
                .setOnInsert("durationMinutes", DEFAULT_DURATION_MINUTES);

        ObjectId id = offer.getId() == null ? nextId(Kind.OFFER) : oid(Kind.OFFER, offer.getId());
        mongo.upsert(byId(id), update, Kind.OFFER.collection());
        offer.setId(MongoIds.toLong(id));
        return offer;
    }

    @Override
    public Optional<MassageForCompany> findById(Long id) {
        return Optional.ofNullable(loader().offer(existingOid(Kind.OFFER, id)));
    }

    @Override
    public List<MassageForCompany> findAll() {
        return find(new Criteria());
    }

    @Override
    public boolean existsById(Long id) {
        return existingOid(Kind.OFFER, id) != null;
    }

    @Override
    public void delete(MassageForCompany offer) {
        deleteById(offer.getId());
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        ObjectId offerId = oid(Kind.OFFER, id);
        // Jak ON DELETE RESTRICT w schemacie relacyjnym
        if (exists(Kind.RESERVATION, query(Criteria.where("offerId").is(offerId)))) {
            throw new IllegalStateException("Nie można usunąć masażu, na który istnieją rezerwacje");
        }
        remove(Kind.OFFER, byId(offerId));
        // Uprawnienia pracowników do usuniętej oferty
        updateMulti(Kind.USER, query(Criteria.where("employee.handledOfferIds").is(offerId)),
                new Update().pull("employee.handledOfferIds", offerId));
    }

    @Override
    public Optional<MassageForCompany> findByMassage(Massage massage) {
        return first(loader().offers(sortedById(query(
                Criteria.where("massageId").is(oid(Kind.MASSAGE, massage.getId())))).limit(1)));
    }

    @Override
    public List<MassageForCompany> findByCompany(Company company) {
        return find(Criteria.where("companyId").is(oid(Kind.COMPANY, company.getId())));
    }

    @Override
    public List<MassageForCompany> findByCompanyCity(String city) {
        List<ObjectId> companyIds = mongo.find(query(NoSqlCompanyStore.inCity(city)), Document.class,
                Kind.COMPANY.collection()).stream().map(doc -> doc.getObjectId(ID)).toList();
        if (companyIds.isEmpty()) {
            return List.of();
        }
        return find(in("companyId", companyIds));
    }

    @Override
    public List<MassageForCompany> findByEmployeeId(Long employeeId) {
        Document user = findOne(Kind.USER, byId(oid(Kind.USER, employeeId)));
        Document employee = user == null ? null : user.get("employee", Document.class);
        List<ObjectId> handled = employee == null ? List.of() : employee.getList("handledOfferIds", ObjectId.class, List.of());
        if (handled.isEmpty()) {
            return List.of();
        }
        return find(in(ID, handled));
    }

    private List<MassageForCompany> find(Criteria criteria) {
        return loader().offers(sortedById(query(criteria)));
    }
}
