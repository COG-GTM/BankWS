# BankWS

*BankWS* is spring-boot application that exposes a soap web service endpoint so third parties on different platforms can invoke
them via SOAP.

## Bussiness Case

A bank has many third-party application that need to access the user transaction history. The user transaction history is stored 
in the core system of the bank. The third-party applications are written with different technologies stack. We need to provide a way 
to expose the information from the core system of the bank in safe manner to all third-party application who need this information.

## Technology

BankWS is using the following technologies:
- Java [version: 11] (the language used to write the application)
- Maven [version:3.6] (the tool for managing dependencies and building the project) 
- Lombok [version:1.18.12] (the java library for removing boiler plate code from pojos)
- Spring-Boot [version:2.3.0.RELEASE] (the framework for creating spring application that just run)
- Spring-Data [version:2.3.0.RELEASE] (the framework for interacting with database)
- H2 Database [version:1.4.2] (the database we use for storing the information in development enviroment)
- Liquibase [version:3.8.9] (the tool for keeping the version control for relational databases)
- JAX-WS [version:2.3.0] (the library for exposing soap web service endpoints)

 ## Implementation Details
 
JAX-WS is an API for producing and consuming REST-style and SOAP-style web services. The @WebService annotation marks the POJO class 
as a web service, and the @WebMethod annotation specifies which of the encapsulated methods is a service operation. In a class annotated as a @WebService, a public instance
method is thereby a service operation even if the method is not annotated.

Below are the SEI (Service Endpoint Interface) and SIB (Service Implementation Bean):
```
@WebService
public interface BankAccountService {
	
	@WebMethod
	public List<Transaction> getTrasactions();
	
	@WebMethod
	public List<Transaction> getTrasactionsForClient(@WebParam String client);

}
```
The *BankAccountService* is the SEI and specifies the service operations.

```
@Service
@WebService(serviceName = "bank-account", endpointInterface = "com.github.rshtishi.bankws.service.BankAccountService")
public class BankAccountServiceImpl implements BankAccountService {
	
	@Autowired
	private TransactionRepository transactionRepository;
	
	@WebMethod(operationName="getTransactions")
	@Override
	public List<Transaction> getTrasactions() {
		List<Transaction> transactions = transactionRepository.findAll();
		return transactions;
	}

	@WebMethod(operationName="getTransactionsForClient")
	@Override
	public List<Transaction> getTrasactionsForClient(@WebParam(name="client") String client) {
		List<Transaction> transactions = transactionRepository.findByClient(client);
		return transactions;
	}

}
```
*BankAccountServiceImpl* is SIB that provides the implementation of the operations specified in SEI.

Below we publish the endopoint for the *BankAccountService* SOAP-based web service:
```
@Configuration
public class SoapPublisher {

	private BankAccountService bankAccountService;
	private SoapProperties soapProperties;

	@Autowired
	public SoapPublisher(BankAccountService bankAccountService, SoapProperties soapProperties) {
		this.bankAccountService = bankAccountService;
		this.soapProperties = soapProperties;
		final String url = this.createUrl();
		Endpoint.publish(url, this.bankAccountService);
	}
	
	private String createUrl() {
		StringBuilder builder = new StringBuilder("http://");
		builder.append(this.soapProperties.getEndpoint().getHost());
		builder.append(":");
		builder.append(this.soapProperties.getEndpoint().getPort());
		builder.append("/");
		builder.append(this.soapProperties.getEndpoint().getName());
		return builder.toString();
	}
}
```

In the application.properties file you can modify the url when you want to endpoint to be published:
```
#SOAP
soap.endpoint.host=localhost
soap.endpoint.port=8888
soap.endpoint.name=baws
```

## Setting up the project

Prerequisites:
 - Git.
 - JDK 11. Newer JDKs (17, 21) fail to compile with `IllegalAccessError` because Lombok 1.18.12 can't access the javac internals.
 - No Maven install is needed: the bundled Maven wrapper (`mvnw`) downloads Maven 3.6.3. A system Maven 3.8.1 or newer fails to resolve `commonj.sdo` (pulled in by `jaxws-ri`), because it blocks the plain-HTTP Eclipse repository that dependency comes from.

Steps:
 - Clone the repository in your computer by executing: ```git clone https://github.com/COG-GTM/BankWS.git```, then ```cd BankWS```
 - If more than one JDK is installed or `JAVA_HOME` is already set, point `JAVA_HOME` at JDK 11 (on Ubuntu amd64: ```export JAVA_HOME=/usr/lib/jvm/java-11-openjdk-amd64```; on arm64 the directory ends in `-arm64`).
 - build the project by executing:  ```sh mvnw clean install``` (`mvnw` is not committed as executable, so run it with `sh`). Port 8888 must be free: the tests start the SOAP endpoint.
 - run the application by executing:  ```sh mvnw spring-boot:run``` (it keeps running and needs ports 8080 and 8888 free)
 - On Windows, run `.\mvnw.cmd clean install` and `.\mvnw.cmd spring-boot:run` instead (PowerShell needs the `.\`); `mvnw.cmd` needs `JAVA_HOME` set to JDK 11 even with one JDK installed.
 - In another terminal, access the wsdl in url: ```http://localhost:8888/baws?wsdl``` to check if application started correctly.
