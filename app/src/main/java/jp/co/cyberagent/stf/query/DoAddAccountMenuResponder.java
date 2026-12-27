package jp.co.cyberagent.stf.query;

import android.accounts.AccountManager;
import android.accounts.AccountManagerFuture;
import android.accounts.AuthenticatorException;
import android.accounts.OperationCanceledException;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import com.google.protobuf.GeneratedMessageLite;
import com.google.protobuf.InvalidProtocolBufferException;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import jp.co.cyberagent.stf.proto.Wire;

public class DoAddAccountMenuResponder extends AbstractResponder {
    private static final String TAG = DoAddAccountMenuResponder.class.getSimpleName();

    public DoAddAccountMenuResponder(Context context) {
        super(context);
    }

    @Override
    public GeneratedMessageLite respond(Wire.Envelope envelope) throws InvalidProtocolBufferException {
        Wire.DoAddAccountMenuRequest request =
                Wire.DoAddAccountMenuRequest.parseFrom(envelope.getMessage());

        boolean success = false;

        try {
            success = showAddAccountMenu();
        } catch (AuthenticatorException e) {
            Log.w(TAG, "Unable to show the menu", e);
        } catch (OperationCanceledException e) {
            // Also after the time limit
            Log.w(TAG, "No menu to show", e);
        } catch (IOException e) {
            Log.w(TAG, "Unable to show the menu", e);
        } catch (RuntimeException e) {
            // The menu belongs to another app, which may not let us start it
            Log.w(TAG, "Unable to show the menu", e);
        }

        return Wire.Envelope.newBuilder()
                .setId(envelope.getId())
                .setType(Wire.MessageType.DO_ADD_ACCOUNT_MENU)
                .setMessage(Wire.DoAddAccountMenuResponse.newBuilder()
                        .setSuccess(success)
                        .build()
                        .toByteString())
                .build();
    }

    @Override
    public void cleanup() {
        // No-op
    }

    private boolean showAddAccountMenu() throws AuthenticatorException, OperationCanceledException, IOException {
        AccountManager account = AccountManager.get(context);
        AccountManagerFuture<Bundle> accountFuture = account.addAccount("com.google", null, null, null, null, null, null);
        Bundle bundle = accountFuture.getResult(APP_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        Intent intent = (Intent)bundle.get(AccountManager.KEY_INTENT);
        if (intent == null) {
            Log.w(TAG, "The authenticator has no menu");
            return false;
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
        return true;
    }
}
