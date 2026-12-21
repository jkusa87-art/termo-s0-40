import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;

/** Runner-local lookup. No credential values, aliases or certificate listings are logged. */
class ResolveSigningAlias {
    static boolean hasCertificate(KeyStore store, String alias, byte[] expected) throws Exception {
        Certificate certificate = store.getCertificate(alias);
        return store.isKeyEntry(alias) && certificate != null
            && MessageDigest.isEqual(expected,
                MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded()));
    }

    public static void main(String[] args) {
        char[] storePassword = System.getenv("LOCAL_STORE_PASSWORD").toCharArray();
        char[] keyPassword = System.getenv("LOCAL_KEY_PASSWORD").toCharArray();
        try {
            KeyStore store;
            try {
                store = KeyStore.getInstance(new File(args[0]), storePassword);
            } catch (Exception e) {
                System.exit(2); // format/password unreadable (no detailed exception)
                return;
            }
            byte[] expected = HexFormat.of().parseHex(args[1]);
            String specified = System.getenv("LOCAL_REQUESTED_ALIAS");
            List<String> matches = new ArrayList<>();
            if (specified != null && !specified.isEmpty()) {
                if (hasCertificate(store, specified, expected)) matches.add(specified);
            } else {
                for (String alias : Collections.list(store.aliases())) {
                    if (hasCertificate(store, alias, expected)) matches.add(alias);
                }
            }
            if (matches.isEmpty()) { System.exit(3); return; }
            if (matches.size() != 1) { System.exit(4); return; }
            String alias = matches.get(0);
            try {
                if (!(store.getKey(alias, keyPassword) instanceof PrivateKey)) {
                    System.exit(5); return;
                }
            } catch (Exception e) {
                System.exit(5); return;
            }
            // Captured privately by Python, never written to CI logs.
            System.out.print(Base64.getEncoder().encodeToString(alias.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            System.exit(6);
        } finally {
            Arrays.fill(storePassword, '\0');
            Arrays.fill(keyPassword, '\0');
        }
    }
}
