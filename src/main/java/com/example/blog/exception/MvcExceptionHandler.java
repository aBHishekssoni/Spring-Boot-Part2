package com.example.blog.exception;

import com.example.blog.controller.HomeController;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

@ControllerAdvice(assignableTypes = HomeController.class)
public class MvcExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ModelAndView handleNotFound(ResourceNotFoundException ex) {

        ModelAndView modelAndView =
                new ModelAndView("error/404");

        modelAndView.setStatus(HttpStatus.NOT_FOUND);

        return modelAndView;
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ModelAndView handleAccessDenied(Exception ex) {

        ModelAndView modelAndView =
                new ModelAndView("error/403");

        modelAndView.setStatus(HttpStatus.FORBIDDEN);

        return modelAndView;
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView handleGeneralError(Exception ex) {

        ModelAndView modelAndView =
                new ModelAndView("error/500");

        modelAndView.setStatus(HttpStatus.INTERNAL_SERVER_ERROR);

        return modelAndView;
    }
}