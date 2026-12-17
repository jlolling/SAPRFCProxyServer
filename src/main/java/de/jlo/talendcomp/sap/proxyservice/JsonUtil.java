/**
 * Copyright 2026 Jan Lolling jan.lolling@gmail.com
 * 
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package de.jlo.talendcomp.sap.proxyservice;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Null-safe access to the attributes of a json object
 */
public class JsonUtil {

	private JsonUtil() {}

	/**
	 * Returns the attribute or null if it is missing or a json null
	 */
	public static JsonNode getJsonNode(JsonNode node, String attribute) {
		if (node == null) {
			throw new IllegalArgumentException("Node name cannot be null");
		}
		if (attribute == null || attribute.trim().isEmpty()) {
			throw new IllegalArgumentException("attribute name cannot be null or empty");
		}
		JsonNode n = node.get(attribute);
		if (n != null && n.isNull() == false && n.isMissingNode() == false) {
			return n;
		} else {
			return null;
		}
	}

	public static String getStringValue(JsonNode node, String attribute) {
		JsonNode n = getJsonNode(node, attribute);
		return n != null ? n.asText() : null;
	}

	public static Integer getIntegerValue(JsonNode node, String attribute) {
		JsonNode n = getJsonNode(node, attribute);
		return n != null ? n.intValue() : null;
	}

	public static Double getDoubleValue(JsonNode node, String attribute) {
		JsonNode n = getJsonNode(node, attribute);
		return n != null ? n.doubleValue() : null;
	}

	public static Boolean getBooleanValue(JsonNode node, String attribute) {
		JsonNode n = getJsonNode(node, attribute);
		return n != null ? n.asBoolean() : null;
	}

}
