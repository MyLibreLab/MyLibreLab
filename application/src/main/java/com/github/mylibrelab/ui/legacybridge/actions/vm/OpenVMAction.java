package com.github.mylibrelab.ui.legacybridge.actions.vm;

import org.jetbrains.annotations.NotNull;

import com.github.mylibrelab.action.Action;
import com.github.mylibrelab.action.ActionContext;
import com.github.mylibrelab.action.BasicAction;
import com.github.mylibrelab.action.ParentGroup;
import com.github.mylibrelab.resources.Resources;

@Action
@ParentGroup(groups = VMActionGroup.class)
public class OpenVMAction extends BasicAction {

    public OpenVMAction() {
        super(Resources.getResourceText("actions.openVM.displayName"));
    }

    @Override
    public void actionPerformed(@NotNull ActionContext context) {
        // TODO: Implement VM opening functionality
        System.out.println("OpenVM action triggered - implementation needed");
    }
}
