package tn.ordolink.delivrance;

import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMResult;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.ws.WebServiceMessage;
import org.springframework.ws.client.WebServiceIOException;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.springframework.ws.client.core.WebServiceMessageCallback;
import org.springframework.ws.soap.client.SoapFaultClientException;
import org.springframework.ws.soap.SoapMessage;
import org.springframework.ws.transport.http.HttpUrlConnectionMessageSender;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

@Component
class AssuranceClient {
    private static final String NS = "http://ordolink.tn/assurance/ws";
    private final WebServiceTemplate template;
    private final String endpoint;
    AssuranceClient(@Value("${ordolink.assurance-url}") String endpoint) throws Exception {
        this.endpoint = endpoint;
        var factory = new org.springframework.ws.soap.saaj.SaajSoapMessageFactory();
        factory.afterPropertiesSet();
        var sender = new HttpUrlConnectionMessageSender();
        sender.setConnectionTimeout(Duration.ofSeconds(4));
        sender.setReadTimeout(Duration.ofSeconds(7));
        this.template = new WebServiceTemplate(factory);
        this.template.setMessageSender(sender);
    }
    Coverage verify(String numeroAssure, UUID ordonnanceId) {
        Element response = call("verifierCouverture", "verifierCouvertureRequest", new String[][]{{"numeroAssure", numeroAssure}, {"ordonnanceId", ordonnanceId.toString()}});
        return new Coverage(Boolean.parseBoolean(value(response, "couverte")), new BigDecimal(value(response, "tauxRemboursement")));
    }
    Refund calculate(String numeroAssure, UUID ordonnanceId, BigDecimal total) {
        Element response = call("calculerRemboursement", "calculerRemboursementRequest", new String[][]{{"numeroAssure", numeroAssure}, {"ordonnanceId", ordonnanceId.toString()}, {"montantTotal", total.toPlainString()}});
        return new Refund(value(response, "remboursementId"), new BigDecimal(value(response, "montantRembourse")));
    }
    boolean cancel(String id) {
        Element response = call("annulerRemboursement", "annulerRemboursementRequest", new String[][]{{"remboursementId", id}});
        return Boolean.parseBoolean(value(response, "annule"));
    }
    private Element call(String operation, String requestName, String[][] fields) {
        try {
            Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
            Element request = doc.createElementNS(NS, "tns:" + requestName); doc.appendChild(request);
            for (String[] field : fields) { Element child = doc.createElementNS(NS, "tns:" + field[0]); child.setTextContent(field[1]); request.appendChild(child); }
            DOMResult result = new DOMResult();
            WebServiceMessageCallback callback = message -> ((SoapMessage) message).setSoapAction(operation);
            template.sendSourceAndReceiveToResult(endpoint, new DOMSource(doc), callback, result);
            return root(result.getNode());
        } catch (SoapFaultClientException ex) {
            String detail = faultDetail(ex);
            if (detail.contains("AssureInconnuFault")) throw new AssureInconnuException(ex.getFaultStringOrReason());
            if (detail.contains("OrdonnanceNonCouverteFault")) throw new OrdonnanceNonCouverteException(ex.getFaultStringOrReason());
            throw new AssuranceRemoteException("Assurance SOAP fault: " + ex.getFaultStringOrReason(), ex);
        } catch (WebServiceIOException ex) {
            throw new AssuranceRemoteException("Assurance service is unavailable", ex);
        } catch (AssureInconnuException | OrdonnanceNonCouverteException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AssuranceRemoteException("Could not call assurance SOAP service", ex);
        }
    }
    private static Element root(Node node) {
        if (node instanceof Document document) return document.getDocumentElement();
        if (node instanceof Element element) return element;
        throw new AssuranceRemoteException("Empty SOAP response");
    }
    private static String value(Element root, String name) {
        var nodes = root.getElementsByTagNameNS(NS, name);
        if (nodes.getLength() == 0) throw new AssuranceRemoteException("Missing SOAP response field " + name);
        return nodes.item(0).getTextContent();
    }
    private static String faultDetail(SoapFaultClientException ex) {
        try {
            if (ex.getSoapFault().getFaultDetail() == null) return "";
            var out = new StringWriter();
            var transformer = TransformerFactory.newInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            transformer.transform(ex.getSoapFault().getFaultDetail().getSource(), new StreamResult(out));
            return out.toString();
        } catch (Exception ignored) { return ""; }
    }
    record Coverage(boolean covered, BigDecimal rate) {}
    record Refund(String id, BigDecimal amount) {}
    static class AssureInconnuException extends RuntimeException { AssureInconnuException(String message) { super(message); } }
    static class OrdonnanceNonCouverteException extends RuntimeException { OrdonnanceNonCouverteException(String message) { super(message); } }
    static class AssuranceRemoteException extends RuntimeException { AssuranceRemoteException(String message) { super(message); } AssuranceRemoteException(String message, Throwable cause) { super(message, cause); } }
}
