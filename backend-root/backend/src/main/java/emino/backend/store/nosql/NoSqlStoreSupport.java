package emino.backend.store.nosql;

import static emino.backend.store.nosql.MongoIds.isGenerated;
import static emino.backend.store.nosql.MongoIds.suffix;
import static emino.backend.store.nosql.MongoIds.toLong;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.BasicQuery;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import emino.backend.store.nosql.MongoIds.Kind;

/** Wspólne narzędzia store'ów bazy NoSQL (MongoDB, surowe dokumenty BSON). */
abstract class NoSqlStoreSupport {

    static final String ID = "_id";

    protected final MongoTemplate mongo;

    protected NoSqlStoreSupport(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    /** Nowy loader na jedno wywołanie – współdzieli powiązane obiekty w obrębie wyniku. */
    protected NoSqlEntityLoader loader() {
        return new NoSqlEntityLoader(mongo);
    }

    protected static <T> Optional<T> first(List<T> list) {
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    protected static Query query(Criteria criteria) {
        return new Query(criteria);
    }

    protected static Query byId(ObjectId id) {
        return query(Criteria.where(ID).is(id));
    }

    protected static Query sortedById(Query query) {
        return query.with(Sort.by(ID));
    }

    protected static Criteria in(String field, Collection<?> values) {
        return Criteria.where(field).in(values);
    }

    protected List<Document> find(Kind kind, Query query) {
        return mongo.find(query, Document.class, kind.collection());
    }

    protected Document findOne(Kind kind, Query query) {
        return mongo.findOne(query, Document.class, kind.collection());
    }

    /** Identyfikatory dokumentów spełniających warunek (bez pobierania pozostałych pól). */
    protected List<ObjectId> ids(Kind kind, Criteria criteria) {
        Query query = query(criteria);
        query.fields().include(ID);
        return find(kind, query).stream().map(doc -> doc.getObjectId(ID)).toList();
    }

    protected boolean exists(Kind kind, Query query) {
        return mongo.exists(query, kind.collection());
    }

    protected void updateFirst(Kind kind, Query query, Update update) {
        mongo.updateFirst(query, update, kind.collection());
    }

    protected void updateMulti(Kind kind, Query query, Update update) {
        mongo.updateMulti(query, update, kind.collection());
    }

    protected void remove(Kind kind, Query query) {
        mongo.remove(query, kind.collection());
    }

    // ------------------------------------------------------------------
    // Identyfikatory
    // ------------------------------------------------------------------

    /**
     * ObjectId obiektu o podanym identyfikatorze aplikacji. Identyfikatory nadane przez aplikację
     * przelicza bez zapytania; pozostałe wyszukuje po końcówce ObjectId (tylko dokumenty główne).
     */
    protected ObjectId oid(Kind kind, Long id) {
        if (id == null) {
            return null;
        }
        if (isGenerated(id)) {
            return MongoIds.of(kind, id);
        }
        ObjectId found = findBySuffix(kind, id);
        return found != null ? found : MongoIds.of(kind, id);
    }

    /** Jak {@link #oid}, ale gwarantuje, że dokument istnieje (null, gdy go brak). */
    protected ObjectId existingOid(Kind kind, Long id) {
        if (id == null) {
            return null;
        }
        ObjectId candidate = oid(kind, id);
        if (exists(kind, byId(candidate))) {
            return candidate;
        }
        // Rzadki przypadek: "obcy" ObjectId, którego końcówka wygląda jak identyfikator aplikacji
        return isGenerated(id) ? findBySuffix(kind, id) : null;
    }

    private ObjectId findBySuffix(Kind kind, long id) {
        if (kind == Kind.BRANCH_OFFICE || kind == Kind.ROOM) {
            return null; // obiekty osadzone mają zawsze identyfikatory w formacie aplikacji
        }
        Document substring = new Document("$substrBytes", List.of(new Document("$toString", "$" + ID), 12, 12));
        BasicQuery query = new BasicQuery(new Document("$expr", new Document("$eq", List.of(substring, suffix(id)))));
        query.fields().include(ID);
        Document found = findOne(kind, query);
        return found == null ? null : found.getObjectId(ID);
    }

    /** Kolejny ObjectId w formacie aplikacji dla dokumentu głównego. */
    protected ObjectId nextId(Kind kind) {
        Query query = query(Criteria.where(ID).gte(kind.min()).lte(kind.max()))
                .with(Sort.by(Sort.Direction.DESC, ID)).limit(1);
        query.fields().include(ID);
        Document last = findOne(kind, query);
        return MongoIds.of(kind, last == null ? 1 : toLong(last.getObjectId(ID)) + 1);
    }

    /** Kolejny ObjectId obiektu osadzonego (oddział lub sala) – maksimum po wszystkich firmach. */
    protected ObjectId nextEmbeddedId(Kind kind) {
        String path = switch (kind) {
            case BRANCH_OFFICE -> "branchOffices";
            case ROOM -> "branchOffices.rooms";
            default -> throw new IllegalArgumentException("Nie jest obiektem osadzonym: " + kind);
        };
        Aggregation aggregation = kind == Kind.ROOM
                ? Aggregation.newAggregation(
                        Aggregation.unwind("branchOffices"),
                        Aggregation.unwind("branchOffices.rooms"),
                        Aggregation.match(Criteria.where(path + "._id").gte(kind.min()).lte(kind.max())),
                        Aggregation.group().max(path + "._id").as("max"))
                : Aggregation.newAggregation(
                        Aggregation.unwind("branchOffices"),
                        Aggregation.match(Criteria.where(path + "._id").gte(kind.min()).lte(kind.max())),
                        Aggregation.group().max(path + "._id").as("max"));
        Document result = mongo.aggregate(aggregation, kind.collection(), Document.class).getUniqueMappedResult();
        ObjectId max = result == null ? null : result.getObjectId("max");
        return MongoIds.of(kind, max == null ? 1 : toLong(max) + 1);
    }
}
