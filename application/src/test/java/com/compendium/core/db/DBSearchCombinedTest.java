/********************************************************************************
 *                                                                              *
 *  (c) Copyright 2010 Verizon Communications USA and The Open University UK    *
 *                                                                              *
 *  This software is freely distributed in accordance with                      *
 *  the GNU Lesser General Public (LGPL) license, version 3 or later            *
 *  as published by the Free Software Foundation.                               *
 *  For details see LGPL: http://www.fsf.org/licensing/licenses/lgpl.html       *
 *               and GPL: http://www.fsf.org/licensing/licenses/gpl-3.0.html    *
 *                                                                              *
 *  This software is provided by the copyright holders and contributors "as is" *
 *  and any express or implied warranties, including, but not limited to, the   *
 *  implied warranties of merchantability and fitness for a particular purpose  *
 *  are disclaimed. In no event shall the copyright owner or contributors be    *
 *  liable for any direct, indirect, incidental, special, exemplary, or         *
 *  consequential damages (including, but not limited to, procurement of        *
 *  substitute goods or services; loss of use, data, or profits; or business    *
 *  interruption) however caused and on any theory of liability, whether in     *
 *  contract, strict liability, or tort (including negligence or otherwise)     *
 *  arising in any way out of the use of this software, even if advised of the  *
 *  possibility of such damage.                                                 *
 *                                                                              *
 ********************************************************************************/

package com.compendium.core.db;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;
import java.util.TreeSet;
import java.util.Vector;

import org.junit.After;
import org.junit.Assume;
import org.junit.Test;

import com.compendium.core.ICoreConstants;

/**
 * Tests the combination of the ignore case option and the database type in DBSearch.matchAttrib.
 * <p>
 * The test that needs a live MySQL/MariaDB server is skipped unless the environment variable
 * CNG_TEST_MYSQL_URL is set (plus CNG_TEST_MYSQL_USER and CNG_TEST_MYSQL_PASSWORD).
 */
public class DBSearchCombinedTest {

	private static final String TABLE = "CngCombinedTest";

	private Connection con = null;

	private static Vector vec(Object... items) {
		Vector v = new Vector();
		for (Object o : items) {
			v.addElement(o);
		}
		return v;
	}

	@Test
	public void ignoreCaseOnMysqlHasUpperAndNoEscapeClause() {
		String q = DBSearch.matchAttrib(vec("Node.Label"), vec("a*", "b"), "OR", true, ICoreConstants.MYSQL_DATABASE);
		assertNotNull(q);
		assertTrue(q, q.contains("UPPER(Node.Label) Like UPPER('a%')"));
		assertFalse(q, q.contains("ESCAPE"));
		assertFalse(q, q.contains("{"));
	}

	@Test
	public void ignoreCaseOnDerbyMatchesBooleanOverload() {
		Vector attrib = vec("Node.Label", "Node.Detail");
		Vector kw = vec("a*", "b");
		assertEquals(DBSearch.matchAttrib(attrib, kw, "AND", true),
				DBSearch.matchAttrib(attrib, kw, "AND", true, ICoreConstants.DERBY_DATABASE));
	}

	@Test
	public void caseSensitiveOnMysqlMatchesTypeOverload() {
		Vector attrib = vec("Node.Label", "Node.Detail");
		Vector kw = vec("a*", "b");
		assertEquals(DBSearch.matchAttrib(attrib, kw, "AND", ICoreConstants.MYSQL_DATABASE),
				DBSearch.matchAttrib(attrib, kw, "AND", false, ICoreConstants.MYSQL_DATABASE));
	}

	// ---- live MySQL / MariaDB test ----

	private void connect() throws Exception {
		String url = System.getenv("CNG_TEST_MYSQL_URL");
		Assume.assumeTrue(url != null && url.length() > 0);
		Class.forName("com.mysql.jdbc.Driver");
		con = DriverManager.getConnection(url, System.getenv("CNG_TEST_MYSQL_USER"), System.getenv("CNG_TEST_MYSQL_PASSWORD"));
		Statement st = con.createStatement();
		try {
			st.executeUpdate("DROP TABLE IF EXISTS " + TABLE);
			st.executeUpdate("CREATE TABLE " + TABLE + " (NodeID VARCHAR(50), Label LONGTEXT, CurrentStatus INTEGER)");
			String[] labels = { "another thing", "Another Thing", "idea", "Idea" };
			for (int i = 0; i < labels.length; i++) {
				st.executeUpdate("INSERT INTO " + TABLE + " VALUES ('n" + i + "', '" + labels[i] + "', 0)");
			}
		} finally {
			st.close();
		}
	}

	@After
	public void cleanUp() {
		if (con != null) {
			try {
				Statement st = con.createStatement();
				try {
					st.executeUpdate("DROP TABLE IF EXISTS " + TABLE);
				} finally {
					st.close();
				}
			} catch (SQLException e) {
				// ignore
			}
			try {
				con.close();
			} catch (SQLException e) {
				// ignore
			}
			con = null;
		}
	}

	@Test
	public void liveIgnoreCaseWildcardOnMysql() throws Exception {
		connect();
		String query = "SELECT Label FROM " + TABLE + " WHERE "
				+ DBSearch.matchAttrib(vec("Label"), vec("ANOTHER*"), "OR", true, ICoreConstants.MYSQL_DATABASE)
				+ " AND ( CurrentStatus = 0) ";
		Set<String> result = new TreeSet<String>();
		Statement st = con.createStatement();
		try {
			ResultSet rs = st.executeQuery(query);
			while (rs.next()) {
				result.add(rs.getString(1));
			}
		} finally {
			st.close();
		}
		Set<String> expected = new TreeSet<String>();
		expected.add("another thing");
		expected.add("Another Thing");
		assertEquals(expected, result);
	}
}
