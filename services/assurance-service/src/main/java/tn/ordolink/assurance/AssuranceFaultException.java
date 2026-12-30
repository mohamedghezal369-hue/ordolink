package tn.ordolink.assurance;

public class AssuranceFaultException extends RuntimeException {
    private final String faultName;

    public AssuranceFaultException(String faultName, String message) {
        super(message);
        this.faultName = faultName;
    }

    public String getFaultName() { return faultName; }
}
