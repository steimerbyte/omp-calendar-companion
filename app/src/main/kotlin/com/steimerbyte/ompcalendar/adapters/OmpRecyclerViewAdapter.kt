package com.steimerbyte.ompcalendar.adapters

import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.recyclerview.widget.RecyclerView
import com.steimerbyte.ompcalendar.activities.SimpleActivity
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.views.MyRecyclerView

abstract class OmpRecyclerViewAdapter(
    protected val activity: SimpleActivity,
    protected val recyclerView: MyRecyclerView,
    protected val itemClick: (Any) -> Unit,
) : RecyclerView.Adapter<OmpRecyclerViewAdapter.ViewHolder>() {
    protected val resources = activity.resources
    protected val layoutInflater = activity.layoutInflater
    protected var textColor = activity.getProperTextColor()
    protected var properPrimaryColor = activity.getProperPrimaryColor()
    protected val selectedKeys = LinkedHashSet<Int>()
    protected var positionOffset = 0

    private var actMode: ActionMode? = null
    private var lastLongPressedItem = -1

    abstract fun getActionMenuId(): Int
    abstract fun prepareActionMode(menu: Menu)
    abstract fun actionItemPressed(id: Int)
    abstract fun getSelectableItemCount(): Int
    abstract fun getIsItemSelectable(position: Int): Boolean
    abstract fun getItemSelectionKey(position: Int): Int?
    abstract fun getItemKeyPosition(key: Int): Int
    abstract fun onActionModeCreated()
    abstract fun onActionModeDestroyed()

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        fun bindView(
            any: Any,
            allowSingleClick: Boolean = true,
            allowLongClick: Boolean = true,
            callback: (View, Int) -> Unit,
        ): View {
            callback(itemView, adapterPosition)
            if (allowSingleClick) {
                itemView.setOnClickListener { viewClicked(any) }
                itemView.setOnLongClickListener {
                    if (allowLongClick) viewLongClicked() else viewClicked(any)
                    true
                }
            } else {
                itemView.setOnClickListener(null)
                itemView.setOnLongClickListener(null)
            }
            return itemView
        }

        private fun viewClicked(any: Any) {
            if (actMode != null) {
                val pos = adapterPosition - positionOffset
                val key = getItemSelectionKey(pos)
                if (key != null) {
                    toggleItemSelection(!selectedKeys.contains(key), pos, true)
                }
            } else {
                itemClick(any)
            }
            lastLongPressedItem = -1
        }

        private fun viewLongClicked() {
            val pos = adapterPosition - positionOffset
            if (actMode == null) {
                startActMode()
            }
            toggleItemSelection(true, pos, true)
            itemLongClicked(pos)
        }
    }

    protected fun createViewHolder(view: View) = ViewHolder(view)

    protected fun bindViewHolder(holder: ViewHolder) {
        holder.itemView.tag = holder
    }

    protected fun setupDragListener(enable: Boolean) {
        recyclerView.setupDragListener(
            if (!enable) null else object : MyRecyclerView.MyDragListener {
                override fun selectItem(position: Int) {
                    toggleItemSelection(true, position, true)
                }

                override fun selectRange(
                    initialSelection: Int,
                    lastDraggedIndex: Int,
                    minReached: Int,
                    maxReached: Int,
                ) {
                    if (initialSelection == lastDraggedIndex) {
                        (minReached..maxReached)
                            .filter { it != initialSelection }
                            .forEach { toggleItemSelection(false, it, true) }
                    } else if (lastDraggedIndex < initialSelection) {
                        (lastDraggedIndex..initialSelection).forEach {
                            toggleItemSelection(true, it, true)
                        }
                        if (minReached > -1 && minReached < lastDraggedIndex) {
                            (minReached until lastDraggedIndex)
                                .filter { it != initialSelection }
                                .forEach { toggleItemSelection(false, it, true) }
                        }
                        if (maxReached > -1) {
                            (initialSelection + 1..maxReached).forEach {
                                toggleItemSelection(false, it, true)
                            }
                        }
                    } else {
                        (initialSelection..lastDraggedIndex).forEach {
                            toggleItemSelection(true, it, true)
                        }
                        if (maxReached > -1 && maxReached > lastDraggedIndex) {
                            (lastDraggedIndex + 1..maxReached)
                                .filter { it != initialSelection }
                                .forEach { toggleItemSelection(false, it, true) }
                        }
                        if (minReached > -1) {
                            (minReached until initialSelection).forEach {
                                toggleItemSelection(false, it, true)
                            }
                        }
                    }
                }
            }
        )
    }

    private fun startActMode() {
        if (getActionMenuId() == 0) {
            return
        }
        selectedKeys.clear()
        actMode = activity.startActionMode(object : ActionMode.Callback {
            override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
                actMode = mode
                activity.menuInflater.inflate(getActionMenuId(), menu)
                prepareActionMode(menu)
                onActionModeCreated()
                updateTitle()
                return true
            }

            override fun onPrepareActionMode(mode: ActionMode, menu: Menu) = true

            override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
                actionItemPressed(item.itemId)
                return true
            }

            override fun onDestroyActionMode(mode: ActionMode) {
                actMode = null
                selectedKeys.clear()
                lastLongPressedItem = -1
                notifyDataSetChanged()
                onActionModeDestroyed()
            }
        })
    }

    fun finishActMode() {
        actMode?.finish()
    }

    protected fun toggleItemSelection(select: Boolean, position: Int, updateTitle: Boolean) {
        if (select && !getIsItemSelectable(position)) {
            return
        }
        val key = getItemSelectionKey(position) ?: return
        if (select) {
            if (selectedKeys.contains(key)) return
            selectedKeys.add(key)
        } else {
            if (!selectedKeys.contains(key)) return
            selectedKeys.remove(key)
        }
        notifyItemChanged(position + positionOffset)
        if (updateTitle) {
            updateTitle()
        }
        if (selectedKeys.isEmpty()) {
            finishActMode()
        }
    }

    protected fun itemLongClicked(position: Int) {
        recyclerView.setDragSelectActive(position)
        if (lastLongPressedItem == -1) {
            lastLongPressedItem = position
            return
        }
        val min = minOf(lastLongPressedItem, position)
        val max = maxOf(lastLongPressedItem, position)
        for (i in min..max) {
            toggleItemSelection(true, i, false)
        }
        updateTitle()
        lastLongPressedItem = position
    }

    protected fun updateTitle() {
        val selectable = getSelectableItemCount()
        val selected = minOf(selectedKeys.size, selectable)
        val title = "$selected / $selectable"
        if (actMode?.title != title) {
            actMode?.title = title
            actMode?.invalidate()
        }
    }

    protected fun getSelectedItemPositions(descending: Boolean = false): ArrayList<Int> {
        val positions = ArrayList<Int>()
        selectedKeys.forEach { key ->
            val position = getItemKeyPosition(key)
            if (position != -1) positions.add(position)
        }
        if (descending) positions.sortDescending()
        return positions
    }

    protected fun removeSelectedItems(positions: ArrayList<Int>) {
        positions.forEach { notifyItemRemoved(it) }
        finishActMode()
    }
}
