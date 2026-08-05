package com.reloy.actions;

import java.lang.reflect.InvocationTargetException;
import java.util.Locale;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.beanutils.PropertyUtils;

import org.apache.struts.action.ActionError;
import org.apache.struts.action.ActionErrors;
import org.apache.struts.action.ActionForm;
import org.apache.struts.action.ActionForward;
import org.apache.struts.action.ActionMapping;
import org.apache.struts.util.MessageResources;

import org.apache.log4j.Logger;

import com.reloy.forms.UserInfoForm;
import com.reloy.model.User;

public final class SaveUserAction extends BaseAction {


    // ----------------------------------------------------- Instance Variables

    /**
     * The <code>Log</code> instance for this application.
     */
		Logger log = Logger.getLogger(SaveUserAction.class);

    // --------------------------------------------------------- Public Methods


    /**
     * Process the specified HTTP request, and create the corresponding HTTP
     * response (or forward to another web component that will create it).
     * Return an <code>ActionForward</code> instance describing where and how
     * control should be forwarded, or <code>null</code> if the response has
     * already been completed.
     *
     * @param mapping The ActionMapping used to select this instance
     * @param actionForm The optional ActionForm bean for this request (if any)
     * @param request The HTTP request we are processing
     * @param response The HTTP response we are creating
     *
     * @exception Exception if the application business logic throws
     *  an exception
     */
    public ActionForward execute(ActionMapping mapping,
				 ActionForm form,
				 HttpServletRequest request,
				 HttpServletResponse response)
		throws Exception {

	// Extract attributes and parameters we will need
		Locale locale = getLocale(request);
		MessageResources messages = getResources(request);
		HttpSession session = request.getSession();
        String editUsername = (String) session.getAttribute("editUsername");
        if (editUsername != null) {
            editUsername = editUsername.trim();
            if (editUsername.length() == 0) {
                editUsername = null;
            }
        }

		UserInfoForm regform = (UserInfoForm) form;
        String postedUsername = regform.getUsername();
        if (postedUsername != null) {
            postedUsername = postedUsername.trim();
        }
		
	// Was this transaction cancelled?
		if (isCancelled(request)) {
			log.info("Action cancelled");
            session.removeAttribute("editUsername");
			return mapping.findForward("success");
		}

    // Validate the transactional control token
		ActionErrors errors = new ActionErrors();
        String effectiveUsername = editUsername != null ? editUsername : postedUsername;

        if (!isTokenValid(request)) {
            errors.add(ActionErrors.GLOBAL_ERROR, new ActionError("error.transaction.token"));
            saveErrors(request, errors);
            return mapping.getInputForward();
        }


	// Validate the request parameters specified by the user
        if (effectiveUsername == null || effectiveUsername.length() == 0) {
            errors.add(ActionErrors.GLOBAL_ERROR, new ActionError("error.username.required"));
        }

        if (editUsername != null && postedUsername != null && !editUsername.equals(postedUsername)) {
            log.warn("Ignored tampered username during edit save: " + postedUsername);
        }

        User user = null;
        if (effectiveUsername != null) {
            user = getUserDAO().getUser(effectiveUsername);
        }

        if (editUsername != null && user == null) {
            errors.add(ActionErrors.GLOBAL_ERROR, new ActionError("error.username.notfound"));
            saveErrors(request, errors);
            return mapping.findForward("viewusers");
        }

        if (user == null) {
            user = new User();
        }

        regform.setUsername(effectiveUsername);

	// Report any errors we have discovered back to the original form
		if (!errors.isEmpty()) {
	    	saveErrors(request, errors);
        	return (mapping.getInputForward());
		}

	// Update the user's persistent profile information
    try {
        PropertyUtils.copyProperties(user, regform);
    } catch (InvocationTargetException e) {
        Throwable t = e.getTargetException();
         if (t == null) {
             t = e;
         }
         log.error("Registration.populate", t);
         throw new ServletException("Registration.populate", t);
     } catch (Throwable t) {
         log.error("Registration.populate", t);
         throw new ServletException("Subscription.populate", t);
     }

    //save user (to original data source
        try {
            getUserDAO().saveUser(user);
        } catch (RuntimeException e) {
            log.error("Registration.save", e);
            errors.add(ActionErrors.GLOBAL_ERROR, new ActionError("error.user.save"));
            saveErrors(request, errors);
            return mapping.getInputForward();
        }

        resetToken(request);
		
	// Remove the obsolete form bean
		if (mapping.getAttribute() != null) {
            if ("request".equals(mapping.getScope()))
                request.removeAttribute(mapping.getAttribute());
            else
                session.removeAttribute(mapping.getAttribute());
        }

		session.removeAttribute("editUsername");

    	return (mapping.findForward("success"));

    }
}