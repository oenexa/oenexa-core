package org.oenexa.security.pqc;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.EncodedKeySpec;
import java.util.HexFormat;
import java.util.regex.Pattern;

import static org.oenexa.security.pqc.PqcWalletAddressVerifier.ML_DSA_65;

/** Verifies the exact UTF-8 bytes signed by the ONXC WASM wallet, using Java 25 JCA. */
public final class MlDsa65WalletSignatureVerifier implements PqcWalletBindingChallengeService.PqcSignatureVerifier {
    private static final String PREFIX = PqcWalletBindingChallengeService.DOMAIN_PREFIX + ":";
    private static final int SIGNATURE_BYTES = 3_309;
    private static final Pattern SIGNATURE = Pattern.compile("(?:0x)?([0-9a-f]{" + SIGNATURE_BYTES * 2 + "})");

    @Override
    public boolean verify(String publicKeyHex, String message, String signatureHex) {
        if (message == null || !message.startsWith(PREFIX) || message.length() == PREFIX.length()
                || signatureHex == null) {
            return false;
        }
        var encoded = SIGNATURE.matcher(signatureHex);
        if (!encoded.matches()) {
            return false;
        }
        try {
            byte[] raw = PqcWalletAddressVerifier.decodeRawMlDsa65PublicKey(publicKeyHex);
            var keySpec = new EncodedKeySpec(raw) {
                @Override
                public String getFormat() {
                    return "RAW";
                }
            };
            var key = KeyFactory.getInstance(ML_DSA_65).generatePublic(keySpec);
            var verifier = Signature.getInstance(ML_DSA_65);
            verifier.initVerify(key);
            verifier.update(message.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(HexFormat.of().parseHex(encoded.group(1)));
        } catch (IllegalArgumentException | GeneralSecurityException rejected) {
            return false;
        }
    }
}
