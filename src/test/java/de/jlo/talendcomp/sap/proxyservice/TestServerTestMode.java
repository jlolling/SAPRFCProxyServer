package de.jlo.talendcomp.sap.proxyservice;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * Startet den SAPRFCProxyServer im Testmode, wie start-testmode.sh, aber
 * innerhalb von JUnit4.
 *
 * Im Testmode wird statt der echten sapjco3.jar die Mock-Bibliothek aus dem
 * Projekt sapjco3-mock verwendet, zusammen mit den Testdaten dort
 * (example/sapjco-mock.properties und example/tables/*.csv).
 *
 * Die Mock-Bibliothek muss im Test-Classpath liegen, d.h. die Maven-Property
 * sapjco3Path muss auf sapjco3-mock/sapjco3.jar zeigen. Ist das nicht der Fall,
 * werden die Tests übersprungen (nicht fehlgeschlagen).
 *
 * Optionale System-Properties (bzw. Umgebungsvariablen):
 * <ul>
 * <li>SAPJCO_MOCK_DIR: Pfad des Projekts sapjco3-mock (Standard: ../sapjco3-mock)</li>
 * <li>testmode.port: Port des Servers (Standard: 9999)</li>
 * <li>testmode.keepRunning=true: der Test {@link #testKeepRunning()} blockiert, bis der
 *     Server per <code>curl -X OPTIONS http://localhost:9999/shutdown</code> beendet wird.
 *     So kann man den Server aus der IDE starten und manuell dagegen testen.</li>
 * </ul>
 */
public class TestServerTestMode {

	private static final String MOCK_MARKER_CLASS = "de.jlo.sapjco.mock.MockSystem";
	private static int port = 9999;
	private static String baseUrl = null;
	private static HttpClient httpClient = null;

	@BeforeClass
	public static void startServer() throws Exception {
		assumeTrue("Mock-Bibliothek nicht im Classpath (Maven-Property sapjco3Path muss auf sapjco3-mock/sapjco3.jar zeigen)", isMockInClasspath());
		File projectDir = new File(System.getProperty("user.dir")).getAbsoluteFile();
		String mockDirStr = getSetting("SAPJCO_MOCK_DIR", new File(projectDir, "../sapjco3-mock").getPath());
		File mockDir = new File(mockDirStr).getCanonicalFile();
		File mockConfig = new File(mockDir, "example/sapjco-mock.properties");
		assumeTrue("Testkonfiguration nicht gefunden: " + mockConfig, mockConfig.isFile());
		File log4jConfig = new File(projectDir, "log4j2.xml");
		assertTrue("log4j2.xml nicht gefunden: " + log4jConfig, log4jConfig.isFile());
		port = Integer.parseInt(getSetting("testmode.port", "9999"));
		baseUrl = "http://localhost:" + port;
		// must be set before the first logger and the mock system are initialized
		System.setProperty("sapjco.mock.config", mockConfig.getPath());
		System.setProperty("log4j2.configurationFile", log4jConfig.getPath());
		System.out.println("Testmode: Testdaten " + mockConfig);
		Main.main(new String[] {"-v", "-p", String.valueOf(port)});
		httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	}

	@AfterClass
	public static void stopServer() {
		if (Main.server != null) {
			Main.stop();
			Main.server = null;
		}
	}

	private static boolean isMockInClasspath() {
		try {
			Class.forName(MOCK_MARKER_CLASS);
			return true;
		} catch (ClassNotFoundException e) {
			return false;
		}
	}

	private static String getSetting(String name, String defaultValue) {
		String value = System.getProperty(name);
		if (value == null || value.trim().isEmpty()) {
			value = System.getenv(name);
		}
		if (value == null || value.trim().isEmpty()) {
			value = defaultValue;
		}
		return value;
	}

	private static String destinationJson(String user, String password) {
		return "\"destination\": {"
				+ "\"destinationType\":\"application_server\","
				+ "\"host\":\"sapapp.mock.local\","
				+ "\"systemNumber\":\"00\","
				+ "\"client\":\"100\","
				+ "\"user\":\"" + user + "\","
				+ "\"password\":\"" + password + "\","
				+ "\"language\":\"DE\"}";
	}

	private HttpResponse<String> post(String path, String payload) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
				.timeout(Duration.ofSeconds(60))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(payload))
				.build();
		return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
	}

	@Test
	public void testPing() throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/ping")).GET().build();
		HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
		assertEquals(200, resp.statusCode());
		assertEquals("pong", resp.body().trim());
	}

	@Test
	public void testSapPing() throws Exception {
		HttpResponse<String> resp = post("/sap-ping", "{" + destinationJson("TESTUSER", "Test1234!") + "}");
		assertEquals(resp.body(), 202, resp.statusCode());
	}

	@Test
	public void testSapPingWrongPassword() throws Exception {
		HttpResponse<String> resp = post("/sap-ping", "{" + destinationJson("TESTUSER", "wrong") + "}");
		assertEquals(400, resp.statusCode());
	}

	@Test
	public void testTableInput() throws Exception {
		String payload = "{" + destinationJson("TESTUSER", "Test1234!") + ","
				+ "\"tableName\":\"T001\","
				+ "\"fields\":\"BUKRS,BUTXT,LAND1\","
				+ "\"offset\":0,"
				+ "\"limit\":100}";
		HttpResponse<String> resp = post("/tableinput", payload);
		System.out.println(resp.body());
		assertEquals(resp.body(), 200, resp.statusCode());
		assertTrue(resp.body(), resp.body().contains("Muster AG"));
		assertFalse("row of client 200 must not be visible in client 100", resp.body().contains("Muster AG (Test)"));
	}

	/**
	 * Hält den Server am Laufen, wenn -Dtestmode.keepRunning=true gesetzt ist
	 * (entspricht dem Verhalten von start-testmode.sh). Sonst sofort fertig.
	 */
	@Test
	public void testKeepRunning() throws Exception {
		if (Boolean.parseBoolean(getSetting("testmode.keepRunning", "false"))) {
			System.out.println("Server läuft auf " + baseUrl + ", beenden mit: curl -X OPTIONS " + baseUrl + "/shutdown");
			Main.server.join();
		}
	}

}
