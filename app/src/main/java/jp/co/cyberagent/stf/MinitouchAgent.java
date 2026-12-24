/*
 *  Copyright (C) 2019 Orange
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 *
 */
package jp.co.cyberagent.stf;

import android.graphics.Point;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.MotionEvent;
import android.view.Surface;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.InvocationTargetException;
import java.util.Locale;
import java.util.Scanner;

import jp.co.cyberagent.stf.compat.InputManagerWrapper;
import jp.co.cyberagent.stf.compat.WindowManagerWrapper;
import jp.co.cyberagent.stf.util.InternalApi;
import jp.co.cyberagent.stf.util.TouchContacts;

public class MinitouchAgent extends Thread {
    private static final String TAG = MinitouchAgent.class.getSimpleName();
    private static final String SOCKET = "minitouchagent";
    // Clients such as stf use this limit to drop extra contacts.
    private static final int MAX_CONTACTS = 2;
    private static final int DEFAULT_MAX_PRESSURE = 0;
    private final int width;
    private final int height;
    private LocalServerSocket serverSocket;

    private final MotionEvent.PointerProperties[] pointerProperties = new MotionEvent.PointerProperties[MAX_CONTACTS];
    private final MotionEvent.PointerCoords[] pointerCoords = new MotionEvent.PointerCoords[MAX_CONTACTS];
    private final TouchContacts contacts = new TouchContacts(MAX_CONTACTS, this::injectTouch);
    private long downTime;

    private final InputManagerWrapper inputManager;
    private final WindowManagerWrapper windowManager;
    private final Handler handler;

    /**
     * Get the width and height of the display by getting the DisplayInfo through reflection
     * Using the android.hardware.display.DisplayManagerGlobal but there might be other ways.
     *
     * @return a Point whose x is the width and y the height of the screen
     */
    static Point getScreenSize() {
        Object displayManager = InternalApi.getSingleton("android.hardware.display.DisplayManagerGlobal");
        try {
            Object displayInfo = displayManager.getClass().getMethod("getDisplayInfo", int.class)
                .invoke(displayManager, Display.DEFAULT_DISPLAY);
            if (displayInfo != null) {
                Class<?> cls = displayInfo.getClass();
                int width = cls.getDeclaredField("logicalWidth").getInt(displayInfo);
                int height = cls.getDeclaredField("logicalHeight").getInt(displayInfo);
                int rotation = cls.getDeclaredField("rotation").getInt(displayInfo);
                if (rotation == Surface.ROTATION_90 || rotation == Surface.ROTATION_270) {
                    return new Point(height, width);
                }
                return new Point(width, height);
            }
        } catch (IllegalAccessException e) {
            e.printStackTrace();
        } catch (InvocationTargetException e) {
            e.printStackTrace();
        } catch (NoSuchMethodException e) {
            e.printStackTrace();
        } catch (NoSuchFieldException e) {
            e.printStackTrace();
        }
        return null;
    }


    /**
     * Keep a way to start only the MinitouchAgent for debugging purpose
     */
    public static void main(String[] args) {
        //To create a Handler our main thread has to prepare the Looper
        Looper.prepare();
        Handler handler = new Handler();
        Point size = getScreenSize();
        if(size != null) {
            MinitouchAgent m = new MinitouchAgent(size.x, size.y, handler);
            m.start();
            Looper.loop();
        } else {
            System.err.println("Couldn't get screen resolution");
            System.exit(1);
        }
    }

    private void injectEvent(InputEvent event) {
        handler.post(() -> inputManager.injectInputEvent(event));
    }

    private float[] calculateCoordsForScreen(TouchContacts.Contact p, int rotation){
        float[] result = new float[2];
        int x_translate=0, y_translate=0;
        if (rotation == 1){
            y_translate = width;
        } else if (rotation == 2){
            x_translate = width;
            y_translate = height;
        } else if (rotation == 3){
            x_translate = height;
        }
        double rad = Math.toRadians(rotation*-90);
        result[0] = (float)(p.x * Math.cos(rad) - p.y * Math.sin(rad))+x_translate;
        result[1] = (float)(p.x * Math.sin(rad) + p.y * Math.cos(rad))+y_translate;
        return result;
    }

    private void injectTouch(int action, TouchContacts.Contact[] pointers, int count) {
        long now = SystemClock.uptimeMillis();
        if (action == MotionEvent.ACTION_DOWN) {
            downTime = now;
        }
        int rotation = windowManager.getRotation();
        for (int i = 0; i < count; i++) {
            float[] screenCoords = calculateCoordsForScreen(pointers[i], rotation);
            pointerProperties[i].id = pointers[i].id;
            pointerCoords[i].x = screenCoords[0];
            pointerCoords[i].y = screenCoords[1];
        }
        injectEvent(MotionEvent.obtain(downTime, now, action, count, pointerProperties,
            pointerCoords, 0, 0, 1f, 1f, 0, 0,
            InputDevice.SOURCE_TOUCHSCREEN, 0));
    }

    private void sendBanner(LocalSocket clientSocket) {
        try{
            OutputStreamWriter out = new OutputStreamWriter(clientSocket.getOutputStream());
            out.write("v 1\n");
            String resolution = String.format(Locale.US, "^ %d %d %d %d%n",
                MAX_CONTACTS, width, height, DEFAULT_MAX_PRESSURE);
            out.write(resolution);
            out.flush();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * Manages the client connection. The client is supposed to be minitouch.
     */
    private void manageClientConnection() {
        while (true) {
            Log.i(TAG, String.format("Listening on %s", SOCKET));
            LocalSocket clientSocket;
            try {
                clientSocket = serverSocket.accept();
                Log.d(TAG, "client connected");
                sendBanner(clientSocket);
                processCommandLoop(clientSocket);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private static int readContact(Scanner scanner) {
        int contact = scanner.nextInt();
        if (contact < 0 || contact >= MAX_CONTACTS) {
            throw new IllegalArgumentException("contact " + contact + " is out of range");
        }
        return contact;
    }

    /**
     * processCommandLoop parses touch related commands sent by stf
     * and inject them in Android InputManager.
     * Commmands can be of type down, up, move, commit, reset, wait
     *
     * @param clientSocket the socket to read on
     */
    private void processCommandLoop(LocalSocket clientSocket) throws IOException{
        try (BufferedReader in = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()))) {
            String cmd;
            while ((cmd = in.readLine()) != null) {
                try (Scanner scanner = new Scanner(cmd)) {
                    scanner.useDelimiter(" ");
                    String type = scanner.next();
                    int contact;
                    switch (type) {
                        case "c":
                            contacts.commit();
                            break;
                        case "r":
                            contacts.reset();
                            break;
                        case "u":
                            contacts.up(readContact(scanner));
                            break;
                        case "d":
                        case "m":
                            contact = readContact(scanner);
                            int x = scanner.nextInt();
                            int y = scanner.nextInt();
                            //scanner.nextInt(); //pressure is currently not supported
                            if (type.equals("m")) {
                                contacts.move(contact, x, y);
                            } else {
                                contacts.down(contact, x, y);
                            }
                            break;
                        case "w":
                            int delayMs = scanner.nextInt();
                            Thread.sleep(delayMs);
                            break;
                        default:
                            System.out.println("could not parse: " + cmd);
                    }
                } catch (RuntimeException e) {
                    // A bad line must not end the thread: an uncaught exception here
                    // kills the whole agent process, key and text input included.
                    System.out.println("could not parse: " + cmd + " (" + e + ")");
                } catch (InterruptedException e) {
                    e.printStackTrace();
                }
            }
        } finally {
            // The client may leave in the middle of a gesture
            contacts.reset();
        }
    }

    public MinitouchAgent(int width, int height, Handler handler) {
        this.width = width;
        this.height = height;
        this.handler = handler;
        inputManager = new InputManagerWrapper();
        windowManager = new WindowManagerWrapper();
        for (int i = 0; i < MAX_CONTACTS; i++) {
            pointerProperties[i] = new MotionEvent.PointerProperties();
            pointerProperties[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            pointerCoords[i] = new MotionEvent.PointerCoords();
            pointerCoords[i].orientation = 0;
            pointerCoords[i].pressure = 1; // pressure and size have to be set
            pointerCoords[i].size = 1;
        }
    }

    @Override
    public void run() {
        try {
            Log.i(TAG, String.format("creating socket %s", SOCKET));
            serverSocket = new LocalServerSocket(SOCKET);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        manageClientConnection();
        try {
            serverSocket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
