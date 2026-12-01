package com.knowledgeforge.app.ui.startup;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.knowledgeforge.app.data.repository.AuthStartupRepository;

/** 为 AuthStartupViewModel 注入启动会话仓库。 */
public final class AuthStartupViewModelFactory implements ViewModelProvider.Factory {

    private final AuthStartupRepository repository;

    public AuthStartupViewModelFactory(AuthStartupRepository repository) {
        this.repository = repository;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(AuthStartupViewModel.class)) {
            return (T) new AuthStartupViewModel(repository);
        }
        throw new IllegalArgumentException("Unknown ViewModel class: " + modelClass.getName());
    }
}
