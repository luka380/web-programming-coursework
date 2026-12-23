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

/** Sends every request to the {@link MealController} method annotated with its HTTP method and path. */
class Router extends HttpServlet {
    private final Map<String, Method> getHandlers = new HashMap<>();
    private final Map<String, Method> postHandlers = new HashMap<>();
    private final MealController controller;

    Router(String adminPassword) {
        controller = new MealController(adminPassword);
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
        if (isFromAnotherSite(request)) {
            Responses.error(response, HttpServletResponse.SC_FORBIDDEN, "This form was sent from another website.");
            return;
        }
        request.setCharacterEncoding("UTF-8");
        dispatch(postHandlers, request, response);
    }

    /** Browsers send the Origin header with every form, so another website cannot order or reset for the user. */
    private static boolean isFromAnotherSite(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        return origin != null && !origin.equals("http://" + request.getHeader("Host"));
    }

    private void dispatch(Map<String, Method> handlers, HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Method handler = handlers.get(request.getRequestURI());
        if (handler == null) {
            Responses.error(response, HttpServletResponse.SC_NOT_FOUND, "There is no such page.");
            return;
        }
        // Pages depend on the session, so a copy saved by the browser could be out of date.
        response.setHeader("Cache-Control", "no-store");
        try {
            handler.invoke(controller, request, response);
        } catch (InvocationTargetException e) {
            throw new ServletException("Handler failed: " + handler.getName(), e.getCause());
        } catch (IllegalAccessException e) {
            throw new ServletException(e);
        }
    }
}
