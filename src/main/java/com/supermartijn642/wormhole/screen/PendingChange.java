package com.supermartijn642.wormhole.screen;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Keeps changed values until the server has answered, so a screen shows them right away.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class PendingChange<T> {

    private static final long TIMEOUT = 3000;

    /**
     * Values sent to the server which it hasn't answered yet, oldest first
     */
    private final Deque<T> sent = new ArrayDeque<>();
    /**
     * Value the server last sent
     */
    private T current;
    private long time;

    public void set(T value){
        this.sent.add(value);
        this.time = System.currentTimeMillis();
    }

    /**
     * @param current value the server last sent
     * @return the last changed value, or the given value if there's no change the server hasn't answered yet
     */
    public T get(T current){
        if(!current.equals(this.current)){
            this.current = current;
            // The server handles changes in order, so it has handled the earlier ones as well
            if(this.sent.contains(current)){
                while(!this.sent.getFirst().equals(current))
                    this.sent.removeFirst();
                this.sent.removeFirst();
            }
        }
        if(System.currentTimeMillis() - this.time > TIMEOUT)
            this.sent.clear();
        return this.sent.isEmpty() ? current : this.sent.getLast();
    }
}
