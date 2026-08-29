/*
===========================================================
PRACTICAL 7: EJB TYPES APPLICATIONS
===========================================================

A) Develop a simple EJB application to demonstrate
   Servlet Hit Count using Singleton Session Bean.

B) Develop a simple visitor statistics application using
   Stateless Session Bean and Message Driven Bean.

C) Develop a simple Marks Entry Application to demonstrate
   accessing database using Stateful Session Bean.

===========================================================
PART A: SERVLET HIT COUNT USING SINGLETON SESSION BEAN
===========================================================
*/


// ---------------------------------------------------------
// A1) index.jsp
// ---------------------------------------------------------

<!DOCTYPE html>
<html>
<head>
<title>Hit Count Demo</title>
</head>
<body>

<form action="ShowHitCountServlet" method="post">

<input type="submit"
value="Take Hit Count demo with EJB Session Singleton Bean"/>

</form>

</body>
</html>


// ---------------------------------------------------------
// A2) STHitCountBean.java
// ---------------------------------------------------------

package EJPracts;

import javax.ejb.Singleton;

@Singleton
public class STHitCountBean {

    private int count;

    public synchronized int incrHitCount() {
        return count++;
    }
}


// ---------------------------------------------------------
// A3) ShowHitCountServlet.java
// ---------------------------------------------------------

package servlet;

import EJPracts.STHitCountBean;
import java.io.IOException;
import java.io.PrintWriter;
import javax.ejb.EJB;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class ShowHitCountServlet extends HttpServlet {

    @EJB
    STHitCountBean cntBean;

    protected void processRequest(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("text/html;charset=UTF-8");

        try (PrintWriter out = response.getWriter()) {

            out.println("<!DOCTYPE html>");
            out.println("<html>");
            out.println("<head>");
            out.println("<title>Servlet ShowHitCountServlet</title>");
            out.println("</head>");
            out.println("<body>");

            out.println("<h1>You have visited this page: "
                    + cntBean.incrHitCount()
                    + " time/s</h1>");

            out.println("</body>");
            out.println("</html>");
        }
    }

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        processRequest(request, response);
    }
}


/*
===========================================================
PART B: VISITOR STATISTICS USING EJB
===========================================================

B1) Create Database and Table
-----------------------------------------------------------
*/


/*
SQL CODE

CREATE DATABASE reg;

USE reg;

CREATE TABLE visitorstat (
    fvisitdate TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    host VARCHAR(45),
    visitcount INT,
    PRIMARY KEY (host)
);

*/


// ---------------------------------------------------------
// B2) index.jsp
// ---------------------------------------------------------

<%@page import="javax.jms.JMSException,
javax.naming.InitialContext,
javax.jms.TextMessage,
javax.jms.MessageProducer,
javax.jms.Session,
javax.jms.Connection,
javax.jms.Queue,
javax.jms.ConnectionFactory" %>

<%@page contentType="text/html" pageEncoding="UTF-8" %>

<!DOCTYPE html>

<%!
private static ConnectionFactory connFact;
private static Queue queue;

Connection conn = null;
Session mysess = null;
MessageProducer msgProducer = null;
TextMessage msg = null;
%>

<html>

<head>

<meta http-equiv="Content-Type"
content="text/html; charset=UTF-8">

<title>Message Driven Bean</title>

</head>

<body style="background-color: graytext;">

<h1>Welcome To Message Driven Bean</h1>

<%
try {

    InitialContext ctx = new InitialContext();

    queue = (Queue) ctx.lookup("jms/Queue");

    connFact = (ConnectionFactory)
            ctx.lookup("jms/QueueFactory");

    conn = connFact.createConnection();

    mysess = conn.createSession(
            false,
            Session.AUTO_ACKNOWLEDGE);

    msgProducer = mysess.createProducer(queue);

    msg = mysess.createTextMessage();

    msg.setText(request.getRemoteAddr());

    msgProducer.send(msg);

} catch (JMSException e) {

    System.out.println(
            "Exception occurred: " + e.toString());
}
%>

</body>
</html>


// ---------------------------------------------------------
// B3) VStatelessBean.java
// ---------------------------------------------------------

package EJPracts;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import javax.ejb.Stateless;

@Stateless
public class VStatelessBean {

    private Connection conn = null;
    private ResultSet rs;
    private Statement stmt = null;
    private String query = null;

    @PostConstruct
    public void connect() {

        try {

            Class.forName(
                    "com.mysql.jdbc.Driver").newInstance();

            String connStr =
                    "jdbc:mysql://localhost/reg";

            conn = DriverManager.getConnection(
                    connStr,
                    "root",
                    "root");

            System.out.println(
                    "Connection Success.");

        } catch (ClassNotFoundException |
                 InstantiationException |
                 IllegalAccessException |
                 SQLException e) {

            System.err.println(
                    "Connection failed.");
        }
    }

    @PreDestroy
    public void disconnect() {

        try {

            conn.close();

            System.out.println(
                    "Connection closed.");

        } catch (SQLException e) {

            System.err.println(
                    "Not able to close connection: "
                    + e.getMessage());
        }
    }

    public void addVisitor(String host) {

        try {

            stmt = conn.createStatement();

            query = "INSERT INTO visitorstat "
                    + "(host, visitcount) VALUES('"
                    + host + "', 1)";

            stmt.executeUpdate(query);

        } catch (SQLException e) {

            try {

                stmt = conn.createStatement();

                query = "UPDATE visitorstat SET "
                        + "visitcount = visitcount + 1 "
                        + "WHERE host = '" + host + "'";

                stmt.executeUpdate(query);

            } catch (SQLException ex) {

                System.err.println(
                        "Cannot update: "
                        + ex.getMessage());
            }
        }
    }
}


// ---------------------------------------------------------
// B4) MsgDrvnBean.java
// ---------------------------------------------------------

package EJPracts;

import javax.annotation.Resource;
import javax.ejb.ActivationConfigProperty;
import javax.ejb.EJB;
import javax.ejb.MessageDriven;
import javax.ejb.MessageDrivenContext;
import javax.jms.JMSException;
import javax.jms.Message;
import javax.jms.MessageListener;
import javax.jms.TextMessage;

@MessageDriven(activationConfig = {

    @ActivationConfigProperty(
        propertyName = "destinationType",
        propertyValue = "javax.jms.Queue"),

    @ActivationConfigProperty(
        propertyName = "destinationLookup",
        propertyValue = "jms/Queue")
})

public class MsgDrvnBean
        implements MessageListener {

    @EJB
    VStatelessBean vs;

    @Resource
    private MessageDrivenContext mdc;

    public MsgDrvnBean() {
    }

    @Override
    public void onMessage(Message message) {

        try {

            if (message instanceof TextMessage) {

                TextMessage msg =
                        (TextMessage) message;

                vs.addVisitor(msg.getText());
            }

        } catch (JMSException e) {

            mdc.setRollbackOnly();
        }
    }
}


/*
===========================================================
PART C: MARKS ENTRY APPLICATION USING EJB
===========================================================

C1) Create Database and Table
-----------------------------------------------------------
*/


/*
SQL CODE

USE reg;

CREATE TABLE marks (
    id INT NOT NULL AUTO_INCREMENT,
    stuName VARCHAR(45),
    sub1 VARCHAR(20),
    sub2 VARCHAR(20),
    sub3 VARCHAR(20),
    PRIMARY KEY (id)
);

*/


// ---------------------------------------------------------
// C2) index.jsp
// ---------------------------------------------------------

<%@page import="java.util.ArrayList,
java.util.Iterator,
java.util.List,
javax.naming.InitialContext,
EJPracts.MarksEntryBean"%>

<%@page contentType="text/html" pageEncoding="UTF-8"%>

<!DOCTYPE html>

<%!
private static MarksEntryBean marksEntry;

public void jspInit() {

    try {

        InitialContext ic =
                new InitialContext();

        marksEntry =
                (MarksEntryBean) ic.lookup(
                "java:global/EJBMarksEntry/MarksEntryBean");

    } catch (Exception ex) {

        System.out.println(
                "Database Error"
                + ex.getMessage());
    }
}
%>

<%
if (request.getParameter("insertMarks") != null) {

    String name;
    String marks1;
    String marks2;
    String marks3;

    name = request.getParameter("stuName");

    marks1 = request.getParameter("sub1");

    marks2 = request.getParameter("sub2");

    marks3 = request.getParameter("sub3");

    marksEntry.addMarks(
            name,
            marks1,
            marks2,
            marks3);
}
%>

<html>

<head>

<meta http-equiv="Content-Type"
content="text/html; charset=UTF-8">

<title>Marks Entry</title>

</head>

<body>

<h2 style="text-align: center;">
Enter Details
</h2>

<br>

<form name="result" method="post">

<table>

<tr>

<td>
Enter Students Name
</td>

<td>

<input type="text"
name="stuName"
value="" />

</td>

</tr>


<tr>

<td>
Enter Subject 1 Marks
</td>

<td>

<input type="text"
name="sub1"
value=""/>

</td>

</tr>


<tr>

<td>
Enter Subject 2 Marks
</td>

<td>

<input type="text"
name="sub2"
value=""/>

</td>

</tr>


<tr>

<td>
Enter Subject 3 Marks
</td>

<td>

<input type="text"
name="sub3"
value=""/>

</td>

</tr>


<tr>

<td colspan="2">

<input type="submit"
value="insertMarks"
name="insertMarks">

</td>

<td></td>

</tr>

</table>

</form>

</body>

</html>


// ---------------------------------------------------------
// C3) MarksEntryBean.java
// ---------------------------------------------------------

package EJPracts;

import java.sql.*;
import java.util.List;
import javax.ejb.Stateful;

@Stateful
public class MarksEntryBean {

    List<String> details;

    String stuName;
    String sub1;
    String sub2;
    String sub3;

    private Connection conn = null;
    private ResultSet rs;
    private Statement stmt = null;
    private String query = null;

    public void createConnection() {

        try {

            Class.forName(
                    "org.gjt.mm.mysql.Driver")
                    .newInstance();

            String connStr =
                    "jdbc:mysql://localhost/reg";

            conn = DriverManager.getConnection(
                    connStr,
                    "root",
                    "root");

        } catch (ClassNotFoundException |
                 IllegalAccessException |
                 InstantiationException |
                 SQLException e) {

            System.err.println(
                    "Database Error."
                    + e.getMessage());
        }
    }

    public void addMarks(
            String stuname,
            String marks1,
            String marks2,
            String marks3) {

        createConnection();

        try {

            stmt = conn.createStatement();

            query = "INSERT INTO marks"
                    + "(stuName,sub1,sub2,sub3)"
                    + " VALUES('"
                    + stuname + "','"
                    + marks1 + "','"
                    + marks2 + "','"
                    + marks3 + "')";

            stmt.executeUpdate(query);

        } catch (SQLException e) {

            System.err.println(
                    "Failed to insert."
                    + e.getMessage());
        }
    }
}


