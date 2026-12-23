package coursework.meals;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Sends every request to the {@link MealController} method annotated with its HTTP method and path. */
class Router extends HttpServlet {
    private final Map<String, Method> getHandlers = new HashMap<>();
    private final Map<String, Method> postHandlers = new HashMap<>();
    // Orders must outlive the browser session that placed them, so they are not stored in HttpSession.
    private final Map<String, Visitor> visitors = new ConcurrentHashMap<>();
    private final MealController controller;

    Router(String adminPassword) {
        controller = new MealController(adminPassword, visitors.values());
        for (Method method : MealController.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GetMapping.class)) {
                getHandlers.put(method.getAnnotation(GetMapping.class).value(), method);
            }
            if (method.isAnnotationPresent(PostMapping.class)) {
                postHandlers.put(method.getAnnotation(PostMapping.class).value(), method);
            }
        }
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        dispatch(getHandlers, request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        dispatch(postHandlers, request, response);
    }

    private void dispatch(Map<String, Method> handlers, HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Method handler = handlers.get(request.getRequestURI());
        if (handler == null) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Visitor visitor = visitors.computeIfAbsent(request.getSession().getId(), id -> new Visitor());
        try {
            handler.invoke(controller, request, response, visitor);
        } catch (InvocationTargetException e) {
            throw new ServletException("Handler failed: " + handler.getName(), e.getCause());
        } catch (IllegalAccessException e) {
            throw new ServletException(e);
        }
    }
}
