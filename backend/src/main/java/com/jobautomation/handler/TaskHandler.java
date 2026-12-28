package com.jobautomation.handler;

import com.jobautomation.entity.Task;

/** Does the work for one type of task. Add a new type of work by adding a class that implements this. */
public interface TaskHandler {

    String type();

    void handle(Task task) throws Exception;
}
