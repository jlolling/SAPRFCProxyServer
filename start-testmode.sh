#!/bin/sh
# Startet den SAPRFCProxyServer im Testmode (macOS / Linux).
#
# Im Testmode wird statt der echten sapjco3.jar die Mock-Bibliothek aus dem
# Projekt sapjco3-mock verwendet, zusammen mit den Testdaten dort
# (example/sapjco-mock.properties und example/tables/*.csv).
#
# Aufruf:   ./start-testmode.sh [weitere Optionen des Servers, z.B. -p 9999]
# Beenden:  Strg+C oder  curl -X OPTIONS http://localhost:9999/shutdown
#
# Optionale Umgebungsvariable:
#   SAPJCO_MOCK_DIR  Pfad des Projekts sapjco3-mock (Standard: ../sapjco3-mock)

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
MOCK_DIR="${SAPJCO_MOCK_DIR:-$SCRIPT_DIR/../sapjco3-mock}"
MOCK_DIR="$(cd "$MOCK_DIR" && pwd)"
MOCK_JAR="$MOCK_DIR/sapjco3.jar"
MOCK_CONFIG="$MOCK_DIR/example/sapjco-mock.properties"
LOG4J_CONFIG="$SCRIPT_DIR/log4j2.xml"
MAIN_CLASS="de.jlo.talendcomp.sap.proxyservice.Main"

if [ ! -f "$MOCK_JAR" ]; then
	echo "Mock-Bibliothek nicht gefunden: $MOCK_JAR" >&2
	echo "Bitte zuerst das Projekt sapjco3-mock bauen (mvn package) oder SAPJCO_MOCK_DIR setzen." >&2
	exit 1
fi
if [ ! -f "$MOCK_CONFIG" ]; then
	echo "Testkonfiguration nicht gefunden: $MOCK_CONFIG" >&2
	exit 1
fi

cd "$SCRIPT_DIR"

# Das Proxy-Jar muss zur Version in der pom.xml passen (in target/ kann noch das
# Jar einer älteren Version liegen), falls nicht vorhanden: bauen
VERSION="$(sed -n 's|.*<version>\(.*\)</version>.*|\1|p' pom.xml | head -n 1)"
PROXY_JAR="$SCRIPT_DIR/target/saprfcproxyserver-$VERSION.jar"
if [ ! -f "$PROXY_JAR" ]; then
	echo "Proxy-Jar der Version $VERSION nicht in target/ gefunden, baue das Projekt ..."
	mvn -q clean package -DskipTests
	if [ ! -f "$PROXY_JAR" ]; then
		echo "Proxy-Jar konnte nicht erstellt werden: $PROXY_JAR" >&2
		exit 1
	fi
fi

echo "Testmode: Mock-Bibliothek $MOCK_JAR"
echo "Testmode: Testdaten       $MOCK_CONFIG"
echo "Proxy-Jar:                $PROXY_JAR"

# Die Mock-Jar steht vor dem Proxy-Jar im Classpath, damit deren com.sap-Klassen
# verwendet werden (und nicht die evtl. in target/ liegende sapjco3.jar).
exec java \
	-Dsapjco.mock.config="$MOCK_CONFIG" \
	-Dlog4j2.configurationFile="$LOG4J_CONFIG" \
	-cp "$MOCK_JAR:$PROXY_JAR" \
	"$MAIN_CLASS" -v "$@"
