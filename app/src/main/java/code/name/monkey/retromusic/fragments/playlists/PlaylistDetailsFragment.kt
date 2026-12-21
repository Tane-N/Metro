package code.name.monkey.retromusic.fragments.playlists

import android.graphics.Color
import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.widget.SearchView
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.adapter.song.OrderablePlaylistSongAdapter
import code.name.monkey.retromusic.databinding.FragmentPlaylistDetailNewBinding
import code.name.monkey.retromusic.db.PlaylistWithSongs
import code.name.monkey.retromusic.db.toSongs
import code.name.monkey.retromusic.extensions.accentColor
import code.name.monkey.retromusic.extensions.elevatedAccentColor
import code.name.monkey.retromusic.extensions.surfaceColor
import code.name.monkey.retromusic.fragments.base.AbsMainActivityFragment
import code.name.monkey.retromusic.fragments.base.AbsPlayerFragment
import code.name.monkey.retromusic.glide.RetroGlideExtension.playlistOptions
import code.name.monkey.retromusic.glide.playlistPreview.PlaylistPreview
import code.name.monkey.retromusic.helper.MusicPlayerRemote
import code.name.monkey.retromusic.helper.menu.PlaylistMenuHelper
import code.name.monkey.retromusic.model.Song
import code.name.monkey.retromusic.util.MusicUtil
import code.name.monkey.retromusic.util.ThemedFastScroller
import com.bumptech.glide.Glide
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.shape.MaterialShapeDrawable
import com.google.android.material.transition.MaterialArcMotion
import com.google.android.material.transition.MaterialContainerTransform
import com.google.android.material.transition.MaterialSharedAxis
import com.h6ah4i.android.widget.advrecyclerview.animator.DraggableItemAnimator
import com.h6ah4i.android.widget.advrecyclerview.draggable.RecyclerViewDragDropManager
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf


class PlaylistDetailsFragment : AbsMainActivityFragment(R.layout.fragment_playlist_detail_new) {
    private val arguments by navArgs<PlaylistDetailsFragmentArgs>()
    private val viewModel by viewModel<PlaylistDetailsViewModel> {
        parametersOf(arguments.extraPlaylistId)
    }

    private var _binding: FragmentPlaylistDetailNewBinding? = null
    private val binding get() = _binding!!

    private lateinit var playlist: PlaylistWithSongs
    private lateinit var playlistSongAdapter: OrderablePlaylistSongAdapter

    private var searchItem: MenuItem? = null
    private val searchBackCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            val panelState = mainActivity.getBottomSheetBehavior().state
            if (panelState == BottomSheetBehavior.STATE_COLLAPSED
                || panelState == BottomSheetBehavior.STATE_HIDDEN
            ) {
                searchItem?.collapseActionView()
                return
            }
            // The now playing panel covers the search, so it has to close first
            val player = mainActivity.supportFragmentManager
                .findFragmentById(R.id.playerFragmentContainer) as? AbsPlayerFragment
            if (player?.collapseQueuePanel() != true) {
                mainActivity.collapsePanel()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sharedElementEnterTransition = MaterialContainerTransform(requireContext(), true).apply {
            drawingViewId = R.id.fragment_container
            scrimColor = Color.TRANSPARENT
            setAllContainerColors(surfaceColor())
            setPathMotion(MaterialArcMotion())
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlaylistDetailNewBinding.bind(view)
        enterTransition = MaterialSharedAxis(MaterialSharedAxis.Z, true).addTarget(view)
        returnTransition = MaterialSharedAxis(MaterialSharedAxis.Z, false)
        mainActivity.setSupportActionBar(binding.toolbar)
        binding.toolbar.title = null
//        binding.container.transitionName = playlist.playlistEntity.playlistName

        setUpRecyclerView()
        setupButtons()
        // The toolbar's own back handling takes priority over the keyboard and the player, closing
        // the search before them. searchBackCallback handles back instead.
        binding.toolbar.setBackInvokedCallbackEnabled(false)
        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            searchBackCallback
        )
        viewModel.getPlaylist().observe(viewLifecycleOwner) { playlistWithSongs ->
            playlist = playlistWithSongs
            Glide.with(this)
                .load(PlaylistPreview(playlistWithSongs))
                .playlistOptions()
                .into(binding.image)
            binding.title.text = playlist.playlistEntity.playlistName
            binding.subtitle.text =
                MusicUtil.getPlaylistInfoString(requireContext(), playlist.songs.toSongs())
            binding.collapsingAppBarLayout.title = playlist.playlistEntity.playlistName
        }
        viewModel.getSongs().observe(viewLifecycleOwner) {
            songs(it.toSongs())
        }
        viewModel.playlistExists().observe(viewLifecycleOwner) {
            if (!it) {
                findNavController().navigateUp()
            }
        }
        postponeEnterTransition()
        view.doOnPreDraw { startPostponedEnterTransition() }
        binding.appBarLayout.statusBarForeground =
            MaterialShapeDrawable.createWithElevationOverlay(requireContext())
    }

    private fun setupButtons() {
        binding.playButton.apply {
            setOnClickListener {
                MusicPlayerRemote.openQueue(playlistSongAdapter.allSongs, 0, true)
            }
            accentColor()
        }
        binding.shuffleButton.apply {
            setOnClickListener {
                MusicPlayerRemote.openAndShuffleQueue(playlistSongAdapter.allSongs, true)
            }
            elevatedAccentColor()
        }
    }

    private fun setUpRecyclerView() {
        playlistSongAdapter = OrderablePlaylistSongAdapter(
            arguments.extraPlaylistId,
            requireActivity(),
            ArrayList(),
            R.layout.item_queue
        )
        playlistSongAdapter.filter(viewModel.searchQuery.orEmpty())

        val dragDropManager = RecyclerViewDragDropManager()

        val wrappedAdapter: RecyclerView.Adapter<*> =
            dragDropManager.createWrappedAdapter(playlistSongAdapter)

        binding.recyclerView.apply {
            adapter = wrappedAdapter
            layoutManager = LinearLayoutManager(requireContext())
            itemAnimator = DraggableItemAnimator()
            dragDropManager.attachRecyclerView(this)
            ThemedFastScroller.create(this)
        }
        playlistSongAdapter.registerAdapterDataObserver(object :
            RecyclerView.AdapterDataObserver() {
            override fun onChanged() {
                super.onChanged()
                checkIsEmpty()
            }
        })
    }

    override fun onCreateMenu(menu: Menu, inflater: MenuInflater) {
        inflater.inflate(R.menu.menu_playlist_detail, menu)
        setupSearch(menu.findItem(R.id.action_search))
    }

    private fun setupSearch(item: MenuItem) {
        searchItem = item
        val searchView = item.actionView as SearchView
        searchView.queryHint = getString(R.string.action_search)
        searchView.maxWidth = Int.MAX_VALUE
        val queryListener = object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String): Boolean = false

            override fun onQueryTextChange(newText: String): Boolean {
                if (newText.isNotEmpty()) {
                    updateSearch(newText)
                } else {
                    onQueryCleared(item, searchView)
                }
                return true
            }
        }
        item.setOnActionExpandListener(object : MenuItem.OnActionExpandListener {
            override fun onMenuItemActionExpand(item: MenuItem): Boolean {
                searchView.setOnQueryTextListener(queryListener)
                updateSearch(viewModel.searchQuery.orEmpty())
                // Collapse the header to make room for the results
                _binding?.appBarLayout?.setExpanded(false)
                return true
            }

            override fun onMenuItemActionCollapse(item: MenuItem): Boolean {
                // Collapsing clears the text, which must not reopen the search
                searchView.setOnQueryTextListener(null)
                updateSearch(null)
                return true
            }
        })

        viewModel.searchQuery?.let { query ->
            item.expandActionView()
            searchView.setQuery(query, false)
            // Don't bring up the keyboard for a restored search
            searchView.clearFocus()
        }
    }

    /**
     * Rebuilding the menu (e.g. on rotation) clears the text of the old search view without
     * calling the collapse listener. That must not erase the stored query, so wait for a possible
     * rebuild to finish and only continue if this item is still the one in the menu.
     */
    private fun onQueryCleared(item: MenuItem, searchView: SearchView) {
        val toolbar = _binding?.toolbar ?: return
        toolbar.post {
            if (_binding != null
                && toolbar.menu.findItem(R.id.action_search) === item
                && item.isActionViewExpanded
                && searchView.query.isEmpty()
            ) {
                updateSearch("")
            }
        }
    }

    private fun updateSearch(query: String?) {
        viewModel.searchQuery = query
        searchBackCallback.isEnabled = query != null
        if (playlistSongAdapter.filter(query.orEmpty())) {
            _binding?.recyclerView?.scrollToPosition(0)
        }
    }

    override fun onMenuItemSelected(item: MenuItem): Boolean {
        // Expanding the search view is handled by the menu itself
        if (item.itemId == R.id.action_search) return false
        return PlaylistMenuHelper.handleMenuClick(requireActivity(), playlist, item)
    }

    private fun checkIsEmpty() {
        // The menu can collapse the search after the view is destroyed
        val binding = _binding ?: return
        val isEmpty = playlistSongAdapter.itemCount == 0
        binding.empty.isVisible = isEmpty
        binding.emptyText.isVisible = isEmpty
        // These play the whole playlist, regardless of the search
        val canPlay = playlistSongAdapter.allSongs.isNotEmpty()
        listOf(binding.playButton, binding.shuffleButton).forEach { button ->
            button.isEnabled = canPlay
            button.alpha = if (canPlay) 1f else 0.5f
        }
        binding.emptyEmoji.isVisible = !playlistSongAdapter.isFiltering
        binding.emptyText.setText(
            if (playlistSongAdapter.isFiltering) R.string.no_results else R.string.no_songs
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    override fun onPause() {
        playlistSongAdapter.saveSongs(playlist.playlistEntity)
        super.onPause()
    }

    fun songs(songs: List<Song>) {
        binding.progressIndicator.hide()
        playlistSongAdapter.swapDataSet(songs)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        searchBackCallback.isEnabled = false
        searchItem = null
        _binding = null
    }
}