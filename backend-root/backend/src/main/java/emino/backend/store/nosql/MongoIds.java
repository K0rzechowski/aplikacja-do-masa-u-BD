package emino.backend.store.nosql;

import org.bson.types.ObjectId;

/**
 * Odwzorowanie identyfikatorów MongoDB (ObjectId) na liczbowe identyfikatory aplikacji (Long).
 * <p>
 * Dokumenty w bazie mają ObjectId w postaci {@code <prefiks rodzaju, 8 znaków hex><numer, 16 znaków hex>},
 * np. firma nr 2 to {@code 65200000 0000000000000002}. Aplikacja widzi ostatnie 48 bitów ObjectId,
 * co dla takich identyfikatorów daje po prostu numer, a dla dowolnego innego ObjectId (np. nadanego
 * przez sterownik) daje liczbę mieszczącą się w bezpiecznym zakresie liczb JavaScriptu (2^53).
 * <p>
 * Nowe dokumenty dostają ObjectId w tym samym formacie (prefiks rodzaju + kolejny numer).
 */
public final class MongoIds {

    /** Identyfikatory nadawane przez aplikację są mniejsze od tej wartości; większe to "obce" ObjectId. */
    static final long GENERATED_LIMIT = 1L << 32;

    private static final int SUFFIX_HEX_LENGTH = 12; // 48 bitów

    /** Rodzaj obiektu: kolekcja, w której leży dokument, i prefiks jego ObjectId. */
    public enum Kind {
        SYMPTOM("symptoms", "65000000"),
        MASSAGE("massages", "65100000"),
        COMPANY("companies", "65200000"),
        /** Osadzone w companies.branchOffices */
        BRANCH_OFFICE("companies", "65210000"),
        /** Osadzone w companies.branchOffices.rooms */
        ROOM("companies", "65220000"),
        OFFER("offers", "65300000"),
        USER("users", "65400000"),
        SHIFT("shifts", "65500000"),
        RESERVATION("reservations", "65600000");

        private final String collection;
        private final String prefix;

        Kind(String collection, String prefix) {
            this.collection = collection;
            this.prefix = prefix;
        }

        public String collection() {
            return collection;
        }

        /** Najmniejszy ObjectId z prefiksem tego rodzaju (do zapytań zakresowych). */
        ObjectId min() {
            return new ObjectId(prefix + "0".repeat(16));
        }

        /** Największy ObjectId nadawany przez aplikację dla tego rodzaju. */
        ObjectId max() {
            return of(this, GENERATED_LIMIT - 1);
        }
    }

    private MongoIds() {
    }

    public static Long toLong(ObjectId id) {
        if (id == null) {
            return null;
        }
        return Long.parseLong(suffix(id), 16);
    }

    /** ObjectId w formacie aplikacji (prefiks rodzaju + numer). */
    public static ObjectId of(Kind kind, long number) {
        return new ObjectId(kind.prefix + String.format("%016x", number));
    }

    /** Czy liczba pochodzi z ObjectId nadanego przez aplikację (a nie z dowolnego ObjectId). */
    static boolean isGenerated(long number) {
        return number >= 0 && number < GENERATED_LIMIT;
    }

    /** Ostatnie 48 bitów ObjectId zapisane jako 12 znaków hex. */
    static String suffix(ObjectId id) {
        String hex = id.toHexString();
        return hex.substring(hex.length() - SUFFIX_HEX_LENGTH);
    }

    static String suffix(long number) {
        return String.format("%0" + SUFFIX_HEX_LENGTH + "x", number);
    }
}
