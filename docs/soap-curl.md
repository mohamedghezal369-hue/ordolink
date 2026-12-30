# Assurance SOAP : appels curl

Le contrat reste le WSDL figé [`assurance.wsdl`](../services/assurance-service/src/main/resources/wsdl/assurance.wsdl). Les exemples utilisent PowerShell et enregistrent chaque enveloppe dans un fichier temporaire avant l'appel.

Le port SOAP direct `8081` n'est pas publié par le Compose normal. Pour ces appels et les autres ports directs des services, démarrez la stack locale avec l'override de développement :

```powershell
docker compose -f docker-compose.yml -f docker-compose.dev.yml up
```

```powershell
$soapUrl = 'http://localhost:8081/ws'
```

## Vérifier la couverture

```powershell
@'
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ass="http://ordolink.tn/assurance/ws"><soapenv:Header/><soapenv:Body><ass:verifierCouvertureRequest><ass:numeroAssure>ASSURE-DEMO-001</ass:numeroAssure><ass:ordonnanceId>11111111-1111-1111-1111-111111111111</ass:ordonnanceId></ass:verifierCouvertureRequest></soapenv:Body></soapenv:Envelope>
'@ | Set-Content -Encoding utf8 .\soap-request.xml
curl.exe -i -H 'Content-Type: text/xml; charset=utf-8' -H 'SOAPAction: verifierCouverture' --data-binary '@soap-request.xml' $soapUrl
```

## Calculer le remboursement

```powershell
@'
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ass="http://ordolink.tn/assurance/ws"><soapenv:Header/><soapenv:Body><ass:calculerRemboursementRequest><ass:numeroAssure>ASSURE-DEMO-001</ass:numeroAssure><ass:ordonnanceId>22222222-2222-2222-2222-222222222222</ass:ordonnanceId><ass:montantTotal>100.00</ass:montantTotal></ass:calculerRemboursementRequest></soapenv:Body></soapenv:Envelope>
'@ | Set-Content -Encoding utf8 .\soap-request.xml
curl.exe -i -H 'Content-Type: text/xml; charset=utf-8' -H 'SOAPAction: calculerRemboursement' --data-binary '@soap-request.xml' $soapUrl
```

Copy the returned `remboursementId`, then call cancellation:

```powershell
$refundId = 'PASTE_RETOUR_remboursementId'
@"
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:ass="http://ordolink.tn/assurance/ws"><soapenv:Header/><soapenv:Body><ass:annulerRemboursementRequest><ass:remboursementId>$refundId</ass:remboursementId></ass:annulerRemboursementRequest></soapenv:Body></soapenv:Envelope>
"@ | Set-Content -Encoding utf8 .\soap-request.xml
curl.exe -i -H 'Content-Type: text/xml; charset=utf-8' -H 'SOAPAction: annulerRemboursement' --data-binary '@soap-request.xml' $soapUrl
```

## Faults

For `AssureInconnuFault`, use `ASSURE-UNKNOWN` in either of the first two request bodies. For `OrdonnanceNonCouverteFault`, first make the demo policy inactive, call the reimbursement operation above, then reactivate the policy:

```powershell
docker compose exec assurance-db psql -U pharmacie -d assurance_db -c "UPDATE insurance_policy SET active = FALSE WHERE numero_assure = 'ASSURE-DEMO-001';"
# Run the calculerRemboursement request above; expect OrdonnanceNonCouverteFault.
docker compose exec assurance-db psql -U pharmacie -d assurance_db -c "UPDATE insurance_policy SET active = TRUE WHERE numero_assure = 'ASSURE-DEMO-001';"
```
