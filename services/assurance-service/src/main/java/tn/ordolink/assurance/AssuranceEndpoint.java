package tn.ordolink.assurance;

import java.math.BigDecimal;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMSource;

@Endpoint
public class AssuranceEndpoint {
    private static final String NS = "http://ordolink.tn/assurance/ws";
    private final AssuranceOperations operations;

    public AssuranceEndpoint(AssuranceOperations operations) { this.operations = operations; }

    @PayloadRoot(namespace = NS, localPart = "verifierCouvertureRequest")
    @ResponsePayload
    public Source verifierCouverture(@RequestPayload Element request) {
        var policy = operations.requirePolicy(value(request, "numeroAssure"));
        return response("verifierCouvertureResponse", e -> {
            child(e, "couverte", Boolean.toString(policy.isActive()));
            child(e, "tauxRemboursement", policy.getTauxRemboursement().toPlainString());
        });
    }

    @PayloadRoot(namespace = NS, localPart = "calculerRemboursementRequest")
    @ResponsePayload
    public Source calculerRemboursement(@RequestPayload Element request) {
        var reimbursement = operations.calculate(value(request, "numeroAssure"), value(request, "ordonnanceId"),
                new BigDecimal(value(request, "montantTotal")));
        return response("calculerRemboursementResponse", e -> {
            child(e, "remboursementId", reimbursement.getRemboursementId());
            child(e, "montantRembourse", reimbursement.getMontantRembourse().toPlainString());
        });
    }

    @PayloadRoot(namespace = NS, localPart = "annulerRemboursementRequest")
    @ResponsePayload
    public Source annulerRemboursement(@RequestPayload Element request) {
        boolean cancelled = operations.cancel(value(request, "remboursementId"));
        return response("annulerRemboursementResponse", e -> child(e, "annule", Boolean.toString(cancelled)));
    }

    private static String value(Element parent, String name) {
        var nodes = parent.getElementsByTagNameNS(NS, name);
        if (nodes.getLength() == 0) throw new IllegalArgumentException("Missing field: " + name);
        return nodes.item(0).getTextContent();
    }

    private static DOMSource response(String root, java.util.function.Consumer<Element> body) {
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
            Element envelope = doc.createElementNS(NS, "tns:" + root);
            doc.appendChild(envelope);
            body.accept(envelope);
            return new DOMSource(doc);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void child(Element parent, String name, String value) {
        Element child = parent.getOwnerDocument().createElementNS(NS, "tns:" + name);
        child.setTextContent(value);
        parent.appendChild(child);
    }
}
