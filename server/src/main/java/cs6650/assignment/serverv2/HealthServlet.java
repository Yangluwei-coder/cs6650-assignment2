package cs6650.assignment.serverv2;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebServlet(name = "HealthServlet", urlPatterns = "/health")
public class HealthServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {

        // 设置返回类型为纯文本
        resp.setContentType("text/plain");
        resp.setCharacterEncoding("UTF-8");

        // 返回 200 OK 状态码和一段文字
        resp.setStatus(HttpServletResponse.SC_OK);
        resp.getWriter().write("OK - Server is running and healthy!");
    }
}