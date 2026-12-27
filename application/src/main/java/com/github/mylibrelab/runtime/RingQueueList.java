/*
 * Copyright (C) 2026 MyLibreLab
 * Based on MyOpenLab by Carmelo Salafia www.myopenlab.de
 * Copyright (C) 2004 Carmelo Salafia cswi@gmx.de
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 *
 */

package com.github.mylibrelab.runtime;

import java.util.AbstractList;
import java.util.Arrays;
import java.util.RandomAccess;

/**
 * Thread-safe, O(1) FIFO ring-buffer implementing {@link java.util.List} for drop-in replacement
 * of legacy {@code Collections.synchronizedList(new ArrayList<>())} event queues.
 *
 * <p>
 * Unlike {@link java.util.ArrayList}, {@code add(e)}, {@code get(0)}, and {@code remove(0)}
 * execute in strict O(1) time without shifting elements, and {@link #awaitNotEmpty(long)} allows
 * consumer threads to wake immediately upon enqueue instead of busy-sleeping.
 */
public final class RingQueueList<E> extends AbstractList<E> implements RandomAccess {

    private static final int DEFAULT_CAPACITY = 64;

    private Object[] elements;
    private int head;
    private int size;

    public RingQueueList() {
        this(DEFAULT_CAPACITY);
    }

    public RingQueueList(final int initialCapacity) {
        int cap = 16;
        while (cap < initialCapacity) {
            cap <<= 1;
        }
        this.elements = new Object[cap];
    }

    @Override
    public synchronized int size() {
        return size;
    }

    @Override
    public synchronized boolean isEmpty() {
        return size == 0;
    }

    @Override
    @SuppressWarnings("unchecked")
    public synchronized E get(final int index) {
        checkIndex(index);
        return (E) elements[(head + index) & (elements.length - 1)];
    }

    @Override
    public synchronized boolean add(final E e) {
        ensureCapacity(size + 1);
        elements[(head + size) & (elements.length - 1)] = e;
        size++;
        notifyAll();
        return true;
    }

    @Override
    @SuppressWarnings("unchecked")
    public synchronized E set(final int index, final E element) {
        checkIndex(index);
        int slot = (head + index) & (elements.length - 1);
        E old = (E) elements[slot];
        elements[slot] = element;
        return old;
    }

    @Override
    @SuppressWarnings("unchecked")
    public synchronized E remove(final int index) {
        checkIndex(index);
        int mask = elements.length - 1;
        if (index == 0) {
            E old = (E) elements[head];
            elements[head] = null;
            head = (head + 1) & mask;
            size--;
            return old;
        }
        if (index == size - 1) {
            int tail = (head + size - 1) & mask;
            E old = (E) elements[tail];
            elements[tail] = null;
            size--;
            return old;
        }
        int targetSlot = (head + index) & mask;
        E old = (E) elements[targetSlot];
        for (int i = index; i < size - 1; i++) {
            elements[(head + i) & mask] = elements[(head + i + 1) & mask];
        }
        elements[(head + size - 1) & mask] = null;
        size--;
        return old;
    }

    /**
     * Removes and returns the head element in O(1), or {@code null} if empty.
     */
    @SuppressWarnings("unchecked")
    public synchronized E pollFirst() {
        if (size == 0) {
            return null;
        }
        E old = (E) elements[head];
        elements[head] = null;
        head = (head + 1) & (elements.length - 1);
        size--;
        return old;
    }

    /**
     * Blocks up to {@code timeoutMillis} until at least one element is present, waking immediately
     * when {@link #add(Object)} is called.
     */
    public synchronized boolean awaitNotEmpty(final long timeoutMillis) throws InterruptedException {
        if (timeoutMillis <= 0L) {
            return size > 0;
        }
        long deadlineNanos = System.nanoTime() + timeoutMillis * 1_000_000L;
        while (size == 0) {
            long remainingMs = (deadlineNanos - System.nanoTime() + 999_999L) / 1_000_000L;
            if (remainingMs <= 0L) {
                break;
            }
            wait(remainingMs);
        }
        return size > 0;
    }

    /**
     * Wakes any thread blocked in {@link #awaitNotEmpty(long)} (for example on VM stop/pause).
     */
    public synchronized void signalAll() {
        notifyAll();
    }

    @Override
    public synchronized void clear() {
        Arrays.fill(elements, null);
        head = 0;
        size = 0;
        notifyAll();
    }

    @Override
    public synchronized boolean equals(final Object o) {
        return super.equals(o);
    }

    @Override
    public synchronized int hashCode() {
        return super.hashCode();
    }

    private void checkIndex(final int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + size);
        }
    }

    private void ensureCapacity(final int needed) {
        if (needed <= elements.length) {
            return;
        }
        int newCap = elements.length << 1;
        Object[] next = new Object[newCap];
        int mask = elements.length - 1;
        for (int i = 0; i < size; i++) {
            next[i] = elements[(head + i) & mask];
        }
        elements = next;
        head = 0;
    }
}
