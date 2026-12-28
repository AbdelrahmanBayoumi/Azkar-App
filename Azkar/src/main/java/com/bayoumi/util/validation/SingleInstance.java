package com.bayoumi.util.validation;

import com.bayoumi.util.Logger;
import javafx.application.Platform;
import javafx.stage.Stage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * @author Bayoumi
 */
public class SingleInstance {

    private static SingleInstance singleInstance = null;
    private final int PORT = 12347;
    private static final String REPLY = "AZKAR";
    private ServerSocket server;
    private Stage currentStage;

    private SingleInstance() {
        singleInstanceApplicationCheck();
    }

    public static SingleInstance getInstance() {
        if (singleInstance == null) {
            singleInstance = new SingleInstance();
        }
        return singleInstance;
    }

    public Stage getCurrentStage() {
        return currentStage;
    }

    public void setCurrentStage(Stage currentStage) {
        this.currentStage = currentStage;
    }

    private void singleInstanceApplicationCheck() {
        try {
            InetAddress localAddress = InetAddress.getLoopbackAddress();
            Logger.debug("Single instance address: " + localAddress + ":" + PORT);
            server = new ServerSocket(PORT, 1, localAddress);
            Logger.debug("Server Online ...");
            // listen to other Instances
            Thread listener = new Thread(() -> {
                try {
                    while (true) {
                        Socket serverClient = server.accept();  //server accept the client connection request
                        listenToInstance(serverClient);
                    }
                } catch (Exception ex) {
                    Logger.error("Error in => listen to other Instances", ex, getClass().getName() + ".singleInstanceApplicationCheck()");
                }
            }, "single-instance-listener");
            listener.setDaemon(true);
            listener.start();
        } catch (IOException iOException) {
            // port is taken -> maybe there is a running instance, notify it to be on Top
            if (notifyRunningInstance(InetAddress.getLoopbackAddress(), PORT)) {
                System.exit(0);
            }
            // nobody answered: the lock could not be taken for another reason, so don't block the app
            Logger.error("Could not bind port " + PORT + " and no Azkar instance answered, starting anyway",
                    iOException, getClass().getName() + ".singleInstanceApplicationCheck()");
        } catch (Exception ex) {
            Logger.error("Single instance check failed, starting anyway", ex, getClass().getName() + ".singleInstanceApplicationCheck()");
        }
    }

    private void listenToInstance(Socket serverClient) {
        try (Socket client = serverClient) {
            client.setSoTimeout(2000); // a silent client must not block the accept loop
            BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream()));
            PrintWriter out = new PrintWriter(client.getOutputStream(), true);
            String clientMessage = in.readLine();
            if (clientMessage != null) {
                out.println(REPLY); // lets the other instance know we are Azkar, not an unrelated program
                Logger.debug("Other Instance: " + clientMessage);
                Platform.runLater(this::openCurrentStage);
            }
        } catch (IOException ex) {
            Logger.error("Error in => listen to other Instances => ", ex, getClass().getName() + ".listenToInstance()");
        }
    }

    /**
     * @return true if a running Azkar instance answered, false if nothing or another program is on the port
     */
    static boolean notifyRunningInstance(InetAddress address, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(address, port), 2000);
            Logger.debug("Connection Success ...");
            socket.setSoTimeout(2000);
            PrintWriter pw = new PrintWriter(socket.getOutputStream(), true);
            pw.println("1");
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            return REPLY.equals(in.readLine());
        } catch (Exception e) {
            Logger.error("Exception in Connecting to server : ", e, SingleInstance.class.getName() + ".notifyRunningInstance()");
            return false;
        }
    }

    public void openCurrentStage() {
        Platform.runLater(() -> {
            if (currentStage == null) {
                Logger.debug("null");
                System.exit(0);
            } else if (currentStage.isIconified()) {
                Logger.debug("isIconified");
                currentStage.setIconified(false);
            } else if (!currentStage.isShowing()) {
                Logger.debug("not isShowing");
                currentStage.show();
                currentStage.toFront();
            } else {
                Logger.debug("setAlwaysOnTop");
                currentStage.setAlwaysOnTop(true);
                currentStage.setAlwaysOnTop(false);
            }
        });
    }
}
