// Copie a security/CryptoFormat.java din serverul Daemon (fără Spring), folosită doar de CryptoSelfTest.
package servercheck;

import java.security.*;
import java.security.spec.X509EncodedKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class CryptoFormat {
    static void require(boolean c,String m){ if(!c) throw new IllegalArgumentException(m); }
    static IllegalArgumentException error(String m){ return new IllegalArgumentException(m); }
    private static final byte[] X_PREFIX=HexFormat.of().parseHex("302a300506032b656e032100");
    private static final byte[] ED_PREFIX=HexFormat.of().parseHex("302a300506032b6570032100");
    public byte[] decode(String value,int expected) {
        try {
            byte[] data=Base64.getDecoder().decode(value);
            require(Base64.getEncoder().encodeToString(data).equals(value),"Noncanonical Base64");
            require(expected<0 || data.length==expected,"Invalid byte length");
            return data;
        } catch(IllegalArgumentException ex) { throw error("Invalid Base64"); }
    }
    private PublicKey key(String value,String algorithm,byte[] prefix) throws GeneralSecurityException {
        byte[] raw=decode(value,32); byte[] der=Arrays.copyOf(prefix,prefix.length+32);
        System.arraycopy(raw,0,der,prefix.length,32);
        return KeyFactory.getInstance(algorithm).generatePublic(new X509EncodedKeySpec(der));
    }
    public void validateKeys(String enc,String sign) {
        try {
            PublicKey x=key(enc,"X25519",X_PREFIX); key(sign,"Ed25519",ED_PREFIX);
            // Reject low-order X25519 inputs using a throwaway local key agreement.
            var kp=KeyPairGenerator.getInstance("X25519").generateKeyPair();
            var ka=javax.crypto.KeyAgreement.getInstance("X25519"); ka.init(kp.getPrivate()); ka.doPhase(x,true);
            byte[] shared=ka.generateSecret(); boolean nonzero=false; for(byte b:shared) nonzero|=b!=0;
            Arrays.fill(shared,(byte)0); require(nonzero,"Invalid X25519 public key");
        } catch(GeneralSecurityException ex) { throw error("Invalid public key"); }
    }
    public void validateEnvelope(String envelope) {
        String[] parts=envelope.split("\\.",-1);
        require(parts.length==2,"Expected HPKE enc.ciphertext");
        decode(parts[0],32); decode(parts[1],48);
    }
    public void verifyTask(UUID task,UUID creator,String payload,String nonce,String tag,String signature,String signingKey) {
        require(decode(payload,-1).length>0,"Empty ciphertext");
        decode(nonce,12); decode(tag,16); byte[] sig=decode(signature,64);
        try {
            Signature verifier=Signature.getInstance("Ed25519"); verifier.initVerify(key(signingKey,"Ed25519",ED_PREFIX));
            verifier.update(String.join("\n","DAEMON-TASK-V1",task.toString(),creator.toString(),nonce,tag,payload).getBytes(StandardCharsets.UTF_8));
            require(verifier.verify(sig),"Invalid task signature");
        } catch(GeneralSecurityException ex) { throw error("Invalid task signature or key"); }
    }
}
