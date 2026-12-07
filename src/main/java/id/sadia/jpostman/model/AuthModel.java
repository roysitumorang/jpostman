package id.sadia.jpostman.model;

/** Authorization settings of a request, folder or collection. Fields may contain {{variables}}. */
public class AuthModel {
    public enum KeyLocation { HEADER, QUERY }

    public AuthType type = AuthType.INHERIT;
    /** Basic and Digest. */
    public String username = "";
    public String password = "";
    /** Bearer. */
    public String token = "";
    /** API key. */
    public String keyName = "X-API-Key";
    public String keyValue = "";
    public KeyLocation keyIn = KeyLocation.HEADER;

    public AuthModel() {
    }

    public AuthModel(AuthType type) {
        this.type = type;
    }

    public AuthModel copy() {
        AuthModel a = new AuthModel(type);
        a.username = username;
        a.password = password;
        a.token = token;
        a.keyName = keyName;
        a.keyValue = keyValue;
        a.keyIn = keyIn;
        return a;
    }

    public static AuthModel basic(String user, String pass) {
        AuthModel a = new AuthModel(AuthType.BASIC);
        a.username = user;
        a.password = pass;
        return a;
    }

    public static AuthModel bearer(String token) {
        AuthModel a = new AuthModel(AuthType.BEARER);
        a.token = token;
        return a;
    }
}
